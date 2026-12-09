package com.BeeByte.app.core.events

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.FlashlightActivityPayload
import com.BeeByte.app.core.model.FlashlightControllerContract
import com.BeeByte.app.core.model.FlashlightState
import com.BeeByte.app.core.model.LiveActivity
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
import kotlin.math.roundToInt

/**
 * Pure mapper translating between UI 0–100% brightness and Android hardware torch strength levels.
 */
internal object FlashlightStrengthMapper {

    fun percentToStrengthLevel(percent: Int, maxLevel: Int): Int {
        val clampedPercent = percent.coerceIn(0, 100)
        if (clampedPercent == 0) return 0
        if (maxLevel <= 1) return 1
        return ((clampedPercent / 100f) * maxLevel)
            .roundToInt()
            .coerceIn(1, maxLevel)
    }

    fun strengthLevelToPercent(level: Int, maxLevel: Int): Int {
        if (level <= 0) return 0
        if (maxLevel <= 1) return 100
        return ((level.toFloat() / maxLevel.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(1, 100)
    }
}

/**
 * Monitors and controls the device rear flashlight with 0–100% brightness support on Android 13+
 * hardware (and clean binary On/Off fallback where variable torch strength is unsupported).
 */
@Singleton
class FlashlightController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activitySink: ActivityEventSink
) : EventMonitor, FlashlightControllerContract {

    override val source: ActivitySource = ActivitySource.SYSTEM

    private val cameraManager: CameraManager by lazy {
        context.getSystemService(CameraManager::class.java)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var torchCameraId: String? = null
    private var maxStrengthLevel: Int = 1
    private var lastNonZeroPercent: Int = 50
    private var started = false
    private var hasShownTorchInSession = false
    private var offMemoryJob: Job? = null
    private var memoryDurationMs: Long = 5_000L

    private val _flashlightState = MutableStateFlow(FlashlightState())
    val flashlightState: StateFlow<FlashlightState> = _flashlightState.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchCameraId) return
            val currentPercent = if (enabled) {
                if (_flashlightState.value.supportsBrightness) {
                    runCatching {
                        val level = cameraManager.getTorchStrengthLevel(cameraId)
                        FlashlightStrengthMapper.strengthLevelToPercent(level, maxStrengthLevel)
                    }.getOrDefault(lastNonZeroPercent.coerceAtLeast(1))
                } else {
                    100
                }
            } else {
                0
            }
            updateStateAndActivity(isOn = enabled, percent = currentPercent)
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (cameraId != torchCameraId) return
            val percent = FlashlightStrengthMapper.strengthLevelToPercent(
                level = newStrengthLevel,
                maxLevel = maxStrengthLevel
            )
            if (percent > 0) {
                lastNonZeroPercent = percent
            }
            updateStateAndActivity(isOn = newStrengthLevel > 0, percent = percent)
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId != torchCameraId) return
            updateStateAndActivity(isOn = false, percent = 0)
        }
    }

    init {
        resolveTorchHardware()
    }

    fun setMemoryDurationSeconds(seconds: Int) {
        memoryDurationMs = seconds.coerceIn(3, 15) * 1000L
    }

    override fun start() {
        if (started) return
        resolveTorchHardware()
        if (torchCameraId == null) return
        try {
            cameraManager.registerTorchCallback(torchCallback, mainHandler)
            started = true
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to register torch callback", t)
        }
    }

    override fun stop() {
        offMemoryJob?.cancel()
        offMemoryJob = null
        hasShownTorchInSession = false
        if (started) {
            try {
                cameraManager.unregisterTorchCallback(torchCallback)
            } catch (_: Throwable) {
            }
            started = false
        }
        scope.launch {
            activitySink.removeActivity(FLASHLIGHT_ACTIVITY_ID)
        }
    }

    override fun setBrightnessPercent(percent: Int) {
        val cameraId = torchCameraId ?: resolveTorchHardware() ?: return
        val clamped = percent.coerceIn(0, 100)
        if (clamped > 0) {
            lastNonZeroPercent = clamped
        }

        // Update UI state immediately so first torch toggle feels instant without waiting on
        // Camera2 Binder IPC, then execute hardware call on Dispatchers.IO.
        val optimisticOn = clamped > 0
        val optimisticPct = if (optimisticOn) {
            if (_flashlightState.value.supportsBrightness) clamped else 100
        } else {
            0
        }
        updateStateAndActivity(isOn = optimisticOn, percent = optimisticPct)

        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    if (clamped == 0) {
                        cameraManager.setTorchMode(cameraId, false)
                    } else if (maxStrengthLevel > 1) {
                        val level = FlashlightStrengthMapper.percentToStrengthLevel(clamped, maxStrengthLevel)
                        cameraManager.turnOnTorchWithStrengthLevel(cameraId, level)
                    } else {
                        cameraManager.setTorchMode(cameraId, true)
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to update flashlight state", t)
                }
            }
        }
    }

    override fun toggle() {
        if (_flashlightState.value.isOn) {
            turnOff()
        } else {
            setBrightnessPercent(lastNonZeroPercent.coerceIn(10, 100))
        }
    }

    override fun turnOff() {
        setBrightnessPercent(0)
    }

    private fun resolveTorchHardware(): String? {
        return try {
            val ids = cameraManager.cameraIdList
            var fallbackId: String? = null
            var backId: String? = null
            var resolvedMax = 1

            for (id in ids) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (!hasFlash) continue

                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val maxLevel =
                    chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1

                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    backId = id
                    resolvedMax = maxLevel
                    break
                } else if (fallbackId == null) {
                    fallbackId = id
                    resolvedMax = maxLevel
                }
            }

            val chosen = backId ?: fallbackId
            torchCameraId = chosen
            maxStrengthLevel = resolvedMax.coerceAtLeast(1)
            _flashlightState.value = _flashlightState.value.copy(
                isAvailable = chosen != null,
                supportsBrightness = maxStrengthLevel > 1,
                maxStrengthLevel = maxStrengthLevel
            )
            chosen
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to inspect camera flash hardware", t)
            null
        }
    }

    private fun updateStateAndActivity(isOn: Boolean, percent: Int) {
        val current = _flashlightState.value
        val displayPercent = if (isOn) {
            if (current.supportsBrightness) percent.coerceIn(1, 100) else 100
        } else {
            0
        }
        if (displayPercent > 0) {
            lastNonZeroPercent = displayPercent
        }
        _flashlightState.value = current.copy(
            isOn = isOn,
            brightnessPercent = displayPercent
        )

        scope.launch {
            if (isOn) {
                offMemoryJob?.cancel()
                offMemoryJob = null
                hasShownTorchInSession = true
                val title = if (current.supportsBrightness) {
                    "Flashlight $displayPercent%"
                } else {
                    "Flashlight On"
                }
                activitySink.upsertActivity(
                    LiveActivity(
                        id = FLASHLIGHT_ACTIVITY_ID,
                        source = ActivitySource.SYSTEM,
                        priority = ActivityPriority.NORMAL,
                        title = title,
                        flashlight = FlashlightActivityPayload(
                            brightnessPercent = displayPercent,
                            supportsBrightness = current.supportsBrightness,
                            isOn = true
                        ),
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            } else if (hasShownTorchInSession) {
                // Retain the turned-off Flashlight token briefly in memory so the user can
                // turn it back on directly from the Live Activity island.
                activitySink.upsertActivity(
                    LiveActivity(
                        id = FLASHLIGHT_ACTIVITY_ID,
                        source = ActivitySource.SYSTEM,
                        priority = ActivityPriority.NORMAL,
                        title = "Flashlight Off",
                        flashlight = FlashlightActivityPayload(
                            brightnessPercent = lastNonZeroPercent,
                            supportsBrightness = current.supportsBrightness,
                            isOn = false
                        ),
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
                if (offMemoryJob?.isActive != true) {
                    offMemoryJob = scope.launch {
                        delay(memoryDurationMs)
                        if (!_flashlightState.value.isOn) {
                            hasShownTorchInSession = false
                            activitySink.removeActivity(FLASHLIGHT_ACTIVITY_ID)
                        }
                    }
                }
            } else {
                activitySink.removeActivity(FLASHLIGHT_ACTIVITY_ID)
            }
        }
    }

    companion object {
        private const val TAG = "BeeByteFlashlight"
        val FLASHLIGHT_ACTIVITY_ID = ActivityId("system:flashlight")
    }
}
