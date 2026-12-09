package com.BeeByte.app.core.events

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.ChargingActivityPayload
import com.BeeByte.app.core.model.ChargingDisplayMode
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
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure mapper converting battery intent extras and hardware properties into normalized
 * percentage, voltage (V), power (W), temperature (°C), and source labels.
 */
internal object ChargingStateMapper {

    fun computeBatteryPercent(level: Int, scale: Int): Int {
        if (level < 0 || scale <= 0) return 0
        return ((level.toFloat() / scale.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }

    fun isPlugged(pluggedFlags: Int): Boolean = pluggedFlags > 0

    fun resolveSourceLabel(pluggedFlags: Int): String = when {
        (pluggedFlags and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "Wireless Charging"
        (pluggedFlags and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "Charging"
        (pluggedFlags and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "USB Charging"
        else -> "Charging"
    }

    fun computeVoltageVolts(voltageMv: Int): Float? {
        if (voltageMv <= 0) return null
        return (voltageMv / 1000f).coerceIn(0.1f, 30f)
    }

    fun computeTemperatureCelsius(tempTenthsC: Int): Float? {
        if (tempTenthsC <= 0) return null
        return (tempTenthsC / 10f).coerceIn(0f, 100f)
    }

    fun computeWatts(currentRaw: Int, voltageVolts: Float?): Float? {
        val v = voltageVolts ?: return null
        if (currentRaw == 0 || currentRaw == Int.MIN_VALUE) return null
        val absVal = abs(currentRaw.toLong())
        val amps = when {
            absVal >= 10_000L -> absVal / 1_000_000f
            absVal >= 50L -> absVal / 1_000f
            else -> return null
        }
        val watts = amps * v
        return if (watts in 0.1f..200f) watts else null
    }
}

/**
 * Monitors power connection and battery level broadcasts to surface an iOS-style transient
 * charging live activity whenever a charger is connected (or when starting while already plugged in).
 */
@Singleton
class ChargingMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activitySink: ActivityEventSink
) : EventMonitor {

    override val source: ActivitySource = ActivitySource.CHARGING

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false
    private var lastPlugged: Boolean? = null
    private var bannerActive = false
    private var displayMode = ChargingDisplayMode.BRIEF_5S
    private var expiryJob: Job? = null
    private var telemetryJob: Job? = null

    private val _batteryPercent = MutableStateFlow(readCurrentBatteryPercent())
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    fun setDisplayMode(mode: ChargingDisplayMode) {
        if (displayMode == mode) return
        displayMode = mode
        if (mode == ChargingDisplayMode.ALWAYS_WHILE_CHARGING) {
            expiryJob?.cancel()
            expiryJob = null
            if (lastPlugged == true && started) {
                triggerChargingBanner(readBatteryIntent())
            }
        } else if (bannerActive) {
            scheduleBannerExpiry()
        }
    }

    private fun readCurrentBatteryPercent(): Int {
        val bm = context.getSystemService(BatteryManager::class.java)
        return bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> handlePowerConnected()
                Intent.ACTION_POWER_DISCONNECTED -> handlePowerDisconnected()
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryChanged(intent)
            }
        }
    }

    override fun start() {
        if (started) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        try {
            val sticky = context.registerReceiver(receiver, filter)
            started = true
            if (sticky != null) {
                val plugged = ChargingStateMapper.isPlugged(
                    sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                )
                lastPlugged = plugged
                if (plugged) {
                    triggerChargingBanner(sticky)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to register charging receiver", t)
        }
    }

    override fun stop() {
        if (started) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
            started = false
        }
        expiryJob?.cancel()
        expiryJob = null
        telemetryJob?.cancel()
        telemetryJob = null
        bannerActive = false
        lastPlugged = null
        scope.launch {
            activitySink.removeActivity(CHARGING_ACTIVITY_ID)
        }
    }

    private fun handlePowerConnected() {
        lastPlugged = true
        val sticky = readBatteryIntent()
        triggerChargingBanner(sticky)
    }

    private fun handlePowerDisconnected() {
        lastPlugged = false
        bannerActive = false
        expiryJob?.cancel()
        expiryJob = null
        telemetryJob?.cancel()
        telemetryJob = null
        scope.launch {
            activitySink.removeActivity(CHARGING_ACTIVITY_ID)
        }
    }

    private fun handleBatteryChanged(intent: Intent) {
        val plugged = ChargingStateMapper.isPlugged(
            intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        )
        _batteryPercent.value = ChargingStateMapper.computeBatteryPercent(
            level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        )
        val wasPlugged = lastPlugged
        lastPlugged = plugged

        if (wasPlugged == false && plugged) {
            triggerChargingBanner(intent)
        } else if (!plugged && bannerActive) {
            handlePowerDisconnected()
        } else if (plugged && bannerActive) {
            publishChargingState(intent, scheduleExpiry = false)
        }
    }

    private fun triggerChargingBanner(batteryIntent: Intent?) {
        bannerActive = true
        publishChargingState(batteryIntent, scheduleExpiry = true)
        startTelemetryRefreshLoop()
    }

    private fun startTelemetryRefreshLoop() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            while (bannerActive) {
                delay(1_800L)
                if (bannerActive) {
                    publishChargingState(readBatteryIntent(), scheduleExpiry = false)
                }
            }
        }
    }

    private fun publishChargingState(batteryIntent: Intent?, scheduleExpiry: Boolean) {
        val bm = context.getSystemService(BatteryManager::class.java)
        val percent = if (batteryIntent != null) {
            ChargingStateMapper.computeBatteryPercent(
                level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            )
        } else {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
        }

        val pluggedFlags = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val label = ChargingStateMapper.resolveSourceLabel(pluggedFlags)
        val voltageVolts = ChargingStateMapper.computeVoltageVolts(
            batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        )
        val tempC = ChargingStateMapper.computeTemperatureCelsius(
            batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        )
        val currentRaw = runCatching {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        }.getOrDefault(0)
        val watts = ChargingStateMapper.computeWatts(currentRaw, voltageVolts)
        val now = System.currentTimeMillis()
        _batteryPercent.value = percent

        scope.launch {
            activitySink.upsertActivity(
                LiveActivity(
                    id = CHARGING_ACTIVITY_ID,
                    source = ActivitySource.CHARGING,
                    priority = ActivityPriority.HIGH,
                    title = label,
                    subtitle = "$percent%",
                    charging = ChargingActivityPayload(
                        batteryPercent = percent,
                        isCharging = true,
                        sourceLabel = label,
                        voltageVolts = voltageVolts,
                        watts = watts,
                        temperatureCelsius = tempC
                    ),
                    updatedAtEpochMs = now,
                    expiresAtEpochMs = if (displayMode == ChargingDisplayMode.BRIEF_5S) {
                        now + CHARGING_BANNER_DURATION_MS
                    } else {
                        null
                    }
                )
            )
        }

        if (scheduleExpiry && displayMode == ChargingDisplayMode.BRIEF_5S) {
            scheduleBannerExpiry()
        }
    }

    private fun scheduleBannerExpiry() {
        expiryJob?.cancel()
        expiryJob = scope.launch {
            delay(CHARGING_BANNER_DURATION_MS)
            if (displayMode == ChargingDisplayMode.BRIEF_5S) {
                bannerActive = false
                telemetryJob?.cancel()
                activitySink.removeActivity(CHARGING_ACTIVITY_ID)
            }
        }
    }

    private fun readBatteryIntent(): Intent? =
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    companion object {
        private const val TAG = "BeeByteCharging"
        private const val CHARGING_BANNER_DURATION_MS = 5_000L
        val CHARGING_ACTIVITY_ID = ActivityId("charging:battery")
    }
}
