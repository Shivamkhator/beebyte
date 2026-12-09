package com.BeeByte.app.core.events

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.LiveActivity
import com.BeeByte.app.core.model.MediaActivityPayload
import com.BeeByte.app.core.model.MediaTransportController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure mapper converting raw metadata + playback state into a [MediaActivityPayload].
 * Returns null only when playback is stopped/inactive or no track/app label is available.
 */
internal object MediaSessionMapper {

    fun isSessionActive(playbackStateCode: Int?): Boolean = when (playbackStateCode) {
        PlaybackState.STATE_PLAYING,
        PlaybackState.STATE_PAUSED,
        PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_CONNECTING,
        PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING,
        PlaybackState.STATE_SKIPPING_TO_NEXT,
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> true
        else -> false
    }

    fun isPlayingState(playbackStateCode: Int?): Boolean =
        playbackStateCode == PlaybackState.STATE_PLAYING ||
            playbackStateCode == PlaybackState.STATE_BUFFERING ||
            playbackStateCode == PlaybackState.STATE_CONNECTING

    fun toPayload(
        title: String?,
        artist: String?,
        packageName: String?,
        playbackStateCode: Int?,
        durationMs: Long = 0L,
        positionMs: Long = 0L,
        playbackSpeed: Float = 1f,
        lastPositionUpdateElapsedMs: Long = 0L,
        artworkVersion: Long = 0L,
        audioOutputLabel: String? = null,
        supportedActionsMask: Long = DEFAULT_SUPPORTED_ACTIONS
    ): MediaActivityPayload? {
        if (!isSessionActive(playbackStateCode)) return null
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isEmpty()) return null
        val hasMask = supportedActionsMask != 0L
        return MediaActivityPayload(
            title = cleanTitle,
            artist = artist?.trim()?.takeIf { it.isNotEmpty() },
            packageName = packageName,
            isPlaying = isPlayingState(playbackStateCode),
            durationMs = durationMs.coerceAtLeast(0L),
            positionMs = positionMs.coerceAtLeast(0L),
            playbackSpeed = if (playbackSpeed > 0f) playbackSpeed else 1f,
            lastPositionUpdateElapsedMs = lastPositionUpdateElapsedMs,
            artworkVersion = artworkVersion,
            audioOutputLabel = audioOutputLabel?.takeIf { it.isNotBlank() },
            canSkipPrevious = !hasMask || (supportedActionsMask and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L,
            canSkipNext = !hasMask || (supportedActionsMask and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L,
            canSeek = !hasMask || (supportedActionsMask and PlaybackState.ACTION_SEEK_TO) != 0L
        )
    }

    private const val DEFAULT_SUPPORTED_ACTIONS =
        PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SEEK_TO
}

/**
 * Monitors ALL active system media sessions (YouTube, Spotify, browsers, video players) via
 * [MediaSessionManager], tracks transport capability flags (prev/next/seek), resolves album art,
 * and retains paused media briefly before clearing.
 */
@Singleton
class MediaSessionMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activitySink: ActivityEventSink
) : EventMonitor, MediaTransportController {

    override val source: ActivitySource = ActivitySource.MEDIA

    private val mediaSessionManager: MediaSessionManager by lazy {
        context.getSystemService(MediaSessionManager::class.java)
    }
    private val audioManager: AudioManager? by lazy {
        context.getSystemService(AudioManager::class.java)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _artwork = MutableStateFlow<Bitmap?>(null)
    val artwork: StateFlow<Bitmap?> = _artwork.asStateFlow()

    private var started = false
    private var activeController: MediaController? = null
    private var pausedMemoryController: MediaController? = null
    private val watchedControllers = linkedMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var lastPublishedPayload: MediaActivityPayload? = null
    private var pauseGraceJob: Job? = null
    private var artworkLoadJob: Job? = null
    private var artworkWatcherJob: Job? = null

    private var artworkVersionCounter = 0L
    private var lastArtworkKey: String? = null
    private var memoryDurationMs: Long = DEFAULT_PAUSE_GRACE_MS

    init {
        scope.launch {
            ListenerConnectionBus.events.collect { connected ->
                if (connected) refresh() else stop()
            }
        }
        scope.launch {
            ListenerConnectionBus.mediaPing.collect {
                if (started) refresh()
            }
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncWatchedControllers(controllers.orEmpty())
    }

    fun setMemoryDurationSeconds(seconds: Int) {
        memoryDurationMs = seconds.coerceIn(3, 15) * 1000L
    }

    override fun start() {
        if (started) {
            refresh()
            return
        }
        if (!BeeByteNotificationListenerService.isEnabled(context)) {
            Log.d(TAG, "Notification access not granted yet; media monitor idle")
            return
        }
        val listenerComponent = BeeByteNotificationListenerService.componentName(context)
        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(
                sessionsListener,
                listenerComponent,
                mainHandler
            )
            started = true
            observeNotificationArtworkUpdates()
            val current = mediaSessionManager.getActiveSessions(listenerComponent)
            syncWatchedControllers(current)
        } catch (se: SecurityException) {
            Log.w(TAG, "Unable to attach media session listener", se)
            started = false
        }
    }

    fun refresh() {
        if (!BeeByteNotificationListenerService.isEnabled(context)) {
            stop()
            return
        }
        if (!started) {
            start()
            return
        }
        try {
            val current = mediaSessionManager.getActiveSessions(
                BeeByteNotificationListenerService.componentName(context)
            )
            syncWatchedControllers(current)
        } catch (se: SecurityException) {
            Log.w(TAG, "Lost notification access while refreshing media sessions", se)
            stop()
        }
    }

    override fun stop() {
        pauseGraceJob?.cancel()
        pauseGraceJob = null
        artworkLoadJob?.cancel()
        artworkLoadJob = null
        artworkWatcherJob?.cancel()
        artworkWatcherJob = null
        if (started) {
            try {
                mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
            } catch (_: Throwable) {
            }
            started = false
        }
        clearWatchedControllers()
        activeController = null
        pausedMemoryController = null
        lastPublishedPayload = null
        _artwork.value = null
        lastArtworkKey = null
        scope.launch {
            activitySink.removeActivity(MEDIA_ACTIVITY_ID)
        }
    }

    override fun togglePlayPause() {
        val controller = activeController ?: pausedMemoryController ?: return
        val isPlaying = MediaSessionMapper.isPlayingState(controller.playbackState?.state)
        if (isPlaying) {
            controller.transportControls.pause()
        } else {
            pauseGraceJob?.cancel()
            controller.transportControls.play()
        }
    }

    override fun skipToNext() {
        val controller = activeController ?: pausedMemoryController ?: return
        val actions = controller.playbackState?.actions ?: 0L
        if (actions == 0L || (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L) {
            controller.transportControls.skipToNext()
        }
    }

    override fun skipToPrevious() {
        val controller = activeController ?: pausedMemoryController ?: return
        val actions = controller.playbackState?.actions ?: 0L
        if (actions == 0L || (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L) {
            controller.transportControls.skipToPrevious()
        }
    }

    override fun seekTo(positionMs: Long) {
        val controller = activeController ?: pausedMemoryController ?: return
        val actions = controller.playbackState?.actions ?: 0L
        if (actions == 0L || (actions and PlaybackState.ACTION_SEEK_TO) != 0L) {
            controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    private fun observeNotificationArtworkUpdates() {
        artworkWatcherJob?.cancel()
        artworkWatcherJob = scope.launch {
            MediaNotificationArtworkCache.artworks.collect { map ->
                val controller = activeController ?: pausedMemoryController ?: return@collect
                val pkg = controller.packageName ?: return@collect
                val notifArt = map[pkg] ?: return@collect
                if (_artwork.value == null) {
                    _artwork.value = notifArt
                    artworkVersionCounter++
                }
            }
        }
    }

    private fun syncWatchedControllers(controllers: List<MediaController>) {
        val incomingTokens = controllers.map { it.sessionToken }.toSet()
        val removedTokens = watchedControllers.keys.filter { it !in incomingTokens }
        removedTokens.forEach { token ->
            watchedControllers.remove(token)?.let { (ctrl, cb) ->
                runCatching { ctrl.unregisterCallback(cb) }
            }
        }

        controllers.forEach { ctrl ->
            if (!watchedControllers.containsKey(ctrl.sessionToken)) {
                val cb = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        reselectBestController()
                    }

                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        reselectBestController()
                    }

                    override fun onSessionDestroyed() {
                        refresh()
                    }
                }
                watchedControllers[ctrl.sessionToken] = ctrl to cb
                runCatching { ctrl.registerCallback(cb, mainHandler) }
            }
        }

        reselectBestController()
    }

    private fun clearWatchedControllers() {
        watchedControllers.values.forEach { (ctrl, cb) ->
            runCatching { ctrl.unregisterCallback(cb) }
        }
        watchedControllers.clear()
    }

    private fun reselectBestController() {
        val allControllers = watchedControllers.values.map { it.first }
        val currentToken = activeController?.sessionToken ?: pausedMemoryController?.sessionToken
        val selected = allControllers.firstOrNull {
            MediaSessionMapper.isPlayingState(it.playbackState?.state)
        } ?: allControllers.firstOrNull {
            MediaSessionMapper.isSessionActive(it.playbackState?.state)
        } ?: allControllers.firstOrNull {
            currentToken != null && it.sessionToken == currentToken
        }

        activeController = selected
        publishFromController(selected)
    }

    private fun publishFromController(controller: MediaController?) {
        if (controller == null) {
            handleInactiveOrPausedFallback()
            return
        }

        val metadata = controller.metadata
        val resolvedTitle = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
        val pkg = controller.packageName.orEmpty()
        val title = resolvedTitle
            ?: lastPublishedPayload?.takeIf { it.packageName == pkg }?.title
            ?: resolveAppLabel(pkg).takeIf { it.isNotBlank() }
            ?: "Playing Media"
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf {
                it.isNotBlank() && it != title
            }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION)?.takeIf {
                it.isNotBlank() && it != title
            }
        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L

        val playbackState = controller.playbackState
        val positionMs = playbackState?.position ?: 0L
        val playbackSpeed = playbackState?.playbackSpeed ?: 1f
        val updateElapsed = playbackState?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()
        val actionsMask = playbackState?.actions ?: 0L

        resolveArtworkAsync(controller, metadata, title)

        val payload = MediaSessionMapper.toPayload(
            title = title,
            artist = artist,
            packageName = pkg,
            playbackStateCode = playbackState?.state,
            durationMs = durationMs,
            positionMs = positionMs,
            playbackSpeed = playbackSpeed,
            lastPositionUpdateElapsedMs = updateElapsed,
            artworkVersion = artworkVersionCounter,
            audioOutputLabel = resolveAudioOutputLabel(),
            supportedActionsMask = actionsMask
        )

        if (payload == null) {
            handleInactiveOrPausedFallback()
            return
        }

        pausedMemoryController = controller
        lastPublishedPayload = payload

        if (payload.isPlaying) {
            pauseGraceJob?.cancel()
            pauseGraceJob = null
        } else {
            schedulePauseRemoval()
        }

        upsertMediaActivity(payload)
    }

    private fun resolveAppLabel(packageName: String): String {
        if (packageName.isBlank()) return ""
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            pm.getApplicationLabel(info).toString()
        }.getOrDefault("")
    }

    private fun resolveAudioOutputLabel(): String {
        val outputs = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty()
        val external = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        } ?: outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (external != null) {
            val product = external.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
            return product ?: when (external.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET -> "Headphones"
                else -> "Bluetooth"
            }
        }
        return "Speaker"
    }

    private fun handleInactiveOrPausedFallback() {
        val last = lastPublishedPayload
        if (last != null) {
            val pausedCopy = last.copy(isPlaying = false)
            lastPublishedPayload = pausedCopy
            upsertMediaActivity(pausedCopy)
            schedulePauseRemoval()
            return
        }
        clearMediaNow()
    }

    private fun schedulePauseRemoval() {
        if (pauseGraceJob?.isActive == true) return
        pauseGraceJob = scope.launch {
            delay(memoryDurationMs)
            val currentPlaying = MediaSessionMapper.isPlayingState(
                activeController?.playbackState?.state
            )
            if (!currentPlaying) {
                clearMediaNow()
            }
        }
    }

    private fun clearMediaNow() {
        pauseGraceJob = null
        lastPublishedPayload = null
        pausedMemoryController = null
        _artwork.value = null
        lastArtworkKey = null
        scope.launch {
            activitySink.removeActivity(MEDIA_ACTIVITY_ID)
        }
    }

    private fun upsertMediaActivity(payload: MediaActivityPayload) {
        scope.launch {
            activitySink.upsertActivity(
                LiveActivity(
                    id = MEDIA_ACTIVITY_ID,
                    source = ActivitySource.MEDIA,
                    priority = ActivityPriority.NORMAL,
                    title = payload.title,
                    subtitle = payload.artist,
                    media = payload,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun resolveArtworkAsync(
        controller: MediaController,
        metadata: MediaMetadata?,
        title: String?
    ) {
        val rawBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (rawBitmap != null) {
            val key = "bmp:${rawBitmap.generationId}:${rawBitmap.width}x${rawBitmap.height}"
            if (key != lastArtworkKey) {
                lastArtworkKey = key
                artworkLoadJob?.cancel()
                _artwork.value = BeeByteNotificationListenerService.scaleBitmapToMax(rawBitmap, 192)
                artworkVersionCounter++
            }
            return
        }

        val uriString = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

        val pkg = controller.packageName.orEmpty()
        val notifCached = MediaNotificationArtworkCache.artworks.value[pkg]
        if (notifCached != null && uriString.isNullOrBlank()) {
            _artwork.value = notifCached
            lastArtworkKey = "notif:$pkg:${title.orEmpty()}"
            artworkVersionCounter++
            return
        }

        if (!uriString.isNullOrBlank()) {
            val uriKey = "uri:$uriString"
            if (uriKey == lastArtworkKey && _artwork.value != null) return
            lastArtworkKey = uriKey
            artworkLoadJob?.cancel()
            artworkLoadJob = scope.launch {
                val decoded = loadLocalArtworkFromUri(uriString) ?: notifCached
                if (decoded != null) {
                    _artwork.value = decoded
                    artworkVersionCounter++
                }
            }
            return
        }

        if (notifCached != null) {
            _artwork.value = notifCached
            lastArtworkKey = "notif:$pkg:${title.orEmpty()}"
            artworkVersionCounter++
        }
    }

    private suspend fun loadLocalArtworkFromUri(uriString: String): Bitmap? =
        withContext(Dispatchers.IO) {
            val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
            val scheme = parsed.scheme.orEmpty().lowercase()
            if (scheme != "content" && scheme != "android.resource" && scheme != "file") {
                return@withContext null
            }
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, parsed)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                    if (maxDim > 192) {
                        val scale = 192f / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }

    companion object {
        private const val TAG = "BeeByteMedia"
        private const val DEFAULT_PAUSE_GRACE_MS = 5_000L
        val MEDIA_ACTIVITY_ID = ActivityId("media:active")
    }
}
