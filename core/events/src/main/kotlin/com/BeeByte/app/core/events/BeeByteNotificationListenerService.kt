package com.BeeByte.app.core.events

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

internal object ListenerConnectionBus {
    private val _events = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val events: SharedFlow<Boolean> = _events.asSharedFlow()

    private val _mediaPing = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val mediaPing: SharedFlow<Unit> = _mediaPing.asSharedFlow()

    fun notifyConnected(connected: Boolean) {
        _events.tryEmit(connected)
    }

    fun pingMediaNotification() {
        _mediaPing.tryEmit(Unit)
    }
}

internal object MediaNotificationArtworkCache {
    private val byPackage = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val artworks: StateFlow<Map<String, Bitmap>> = byPackage.asStateFlow()

    fun put(packageName: String, bitmap: Bitmap) {
        byPackage.update { current -> current + (packageName to bitmap) }
    }

    fun remove(packageName: String) {
        byPackage.update { current -> current - packageName }
    }

    fun clear() {
        byPackage.value = emptyMap()
    }
}

/**
 * Listens locally to system notifications for Media artwork fallbacks, Calls, Rich Previews & OTPs,
 * Screen Recording/Cast, Maps Navigation, Timers/Stopwatch, and Delivery/Download Progress.
 */
class BeeByteNotificationListenerService : NotificationListenerService() {

    private val appNameCache = ConcurrentHashMap<String, String>()

    override fun onListenerConnected() {
        NotificationRegistry.attachListener(this)
        ListenerConnectionBus.notifyConnected(true)
        val initialActive = runCatching { activeNotifications }.getOrNull().orEmpty()
        NavigationNotificationBus.replaceAll(initialActive.mapNotNull { it.toRawNavigationOrNull() })
        RichNotificationBus.replaceAll(initialActive.mapNotNull { it.toRichSnapshotOrNull() })
        initialActive.forEach { cacheMediaArtworkIfPresent(it) }
    }

    override fun onListenerDisconnected() {
        NotificationRegistry.detachListener(this)
        ListenerConnectionBus.notifyConnected(false)
        NavigationNotificationBus.clear()
        RichNotificationBus.clear()
        NotificationRegistry.clear()
        MediaNotificationArtworkCache.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        cacheMediaArtworkIfPresent(notification)

        val rawNav = notification.toRawNavigationOrNull()
        if (rawNav != null) {
            NavigationNotificationBus.upsert(rawNav)
        } else {
            NavigationNotificationBus.remove(notification.key)
        }

        val rich = notification.toRichSnapshotOrNull()
        if (rich != null) {
            RichNotificationBus.upsert(rich, notifyNewPost = true)
        } else {
            RichNotificationBus.remove(notification.key)
            if (rawNav == null) {
                NotificationRegistry.remove(notification.key)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val sbnNonNull = sbn ?: return
        NavigationNotificationBus.remove(sbnNonNull.key)
        RichNotificationBus.remove(sbnNonNull.key)
        NotificationRegistry.remove(sbnNonNull.key)
        if (sbnNonNull.isMediaStyleNotification()) {
            sbnNonNull.packageName?.let { MediaNotificationArtworkCache.remove(it) }
        }
    }

    private fun resolveAppLabel(packageName: String): String {
        if (packageName.isBlank()) return ""
        appNameCache[packageName]?.let { return it }
        val resolved = runCatching {
            val info = packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L)
            )
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName.substringAfterLast('.'))
        appNameCache[packageName] = resolved
        return resolved
    }

    private fun cacheMediaArtworkIfPresent(sbn: StatusBarNotification) {
        if (!sbn.isMediaStyleNotification()) return
        ListenerConnectionBus.pingMediaNotification()
        val pkg = sbn.packageName ?: return
        val largeIcon = sbn.notification?.getLargeIcon() ?: return
        val drawable = runCatching { largeIcon.loadDrawable(this) }.getOrNull() ?: return
        val bitmap = when (drawable) {
            is BitmapDrawable -> drawable.bitmap
            else -> {
                val w = drawable.intrinsicWidth.coerceIn(1, 192)
                val h = drawable.intrinsicHeight.coerceIn(1, 192)
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                }
            }
        }
        if (bitmap != null && !bitmap.isRecycled) {
            MediaNotificationArtworkCache.put(pkg, scaleBitmapToMax(bitmap, 192))
        }
    }

    private fun StatusBarNotification.isMediaStyleNotification(): Boolean {
        val n = notification ?: return false
        val extras = n.extras
        return extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true ||
            n.category == Notification.CATEGORY_TRANSPORT
    }

    private fun StatusBarNotification.toRawNavigationOrNull(): RawNavigationNotification? {
        val n = notification ?: return null
        val extras = n.extras
        val lineText = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            ?.joinToString(" · ")
        val primaryText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val combinedText = listOfNotNull(
            primaryText?.trim()?.takeIf(String::isNotEmpty),
            lineText?.takeIf { it.isNotEmpty() && !it.equals(primaryText, ignoreCase = true) }
        ).joinToString(" · ").ifBlank { null }
        val raw = RawNavigationNotification(
            key = key,
            packageName = packageName.orEmpty(),
            category = n.category,
            isOngoing = (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0 || isOngoing,
            title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString(),
            text = combinedText,
            subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            infoText = extras?.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString(),
            progress = extras?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0,
            progressMax = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
        )
        return raw.takeIf { NavigationNotificationMapper.isNavigationNotification(it) }?.also {
            NotificationRegistry.put(key, n)
        }
    }

    private fun StatusBarNotification.toRichSnapshotOrNull(): RawNotificationSnapshot? {
        val n = notification ?: return null
        if (isMediaStyleNotification()) return null
        val extras = n.extras ?: return null
        val pkg = packageName.orEmpty()
        val actions = NotificationRegistry.put(key, n)
        return RawNotificationSnapshot(
            key = key,
            packageName = pkg,
            appName = resolveAppLabel(pkg),
            category = n.category,
            isOngoing = (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0 || isOngoing,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString(),
            progress = extras.getInt(Notification.EXTRA_PROGRESS, 0),
            progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0),
            progressIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false),
            usesChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false),
            chronometerCountDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false),
            whenEpochMs = n.`when`,
            nowEpochMs = System.currentTimeMillis(),
            nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            actions = actions,
            isGroupSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        )
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context, BeeByteNotificationListenerService::class.java)

        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)

        internal fun scaleBitmapToMax(source: Bitmap, maxPx: Int): Bitmap {
            if (source.width <= maxPx && source.height <= maxPx) return source
            val ratio = minOf(maxPx.toFloat() / source.width, maxPx.toFloat() / source.height)
            val w = (source.width * ratio).toInt().coerceAtLeast(1)
            val h = (source.height * ratio).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(source, w, h, true)
        }
    }
}
