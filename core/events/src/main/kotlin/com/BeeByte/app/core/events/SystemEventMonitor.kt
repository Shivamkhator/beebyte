package com.BeeByte.app.core.events

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.EventTogglesConfig
import com.BeeByte.app.core.model.LiveActivity
import com.BeeByte.app.core.model.SystemAlertPayload
import com.BeeByte.app.core.model.SystemAlertType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Monitors transient device/connectivity state transitions (Low Battery, Wi-Fi, Headphones,
 * Bluetooth, Airplane mode, Hotspot, VPN, Do Not Disturb, Adaptive Brightness, Dark Mode,
 * Auto-Rotate, and USB devices) cleanly on-device without background polling.
 */
@Singleton
class SystemEventMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activitySink: ActivityEventSink
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val connectivityManager by lazy { context.getSystemService(ConnectivityManager::class.java) }
    private val audioManager by lazy { context.getSystemService(AudioManager::class.java) }
    private val notificationManager by lazy { context.getSystemService(NotificationManager::class.java) }

    private var started = false
    private var toggles = EventTogglesConfig()
    private var transientClearJob: Job? = null
    private var lowBatteryActive = false

    private var lastWifiConnected: Boolean? = null
    private var lastMobileDataConnected: Boolean? = null
    private var lastVpnConnected: Boolean? = null
    private var lastHeadphonesConnected: Boolean? = null
    private var lastRingerMode: Int? = null
    private var lastDarkMode: Boolean? = null
    private var lastBrightnessMode: Int? = null
    private var lastAutoRotate: Int? = null
    private var lastBluetoothOn: Boolean? = null
    private var lastHotspotOn: Boolean? = null
    private var lastDndActive: Boolean? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBattery(intent)
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                    val on = intent.getBooleanExtra("state", false)
                    emitTransient(
                        SystemAlertType.AIRPLANE_MODE,
                        title = if (on) "Airplane Mode On" else "Airplane Mode Off",
                        subtitle = if (on) "Radios disabled" else "Radios restored",
                        isPositive = on
                    )
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val on = when (state) {
                        BluetoothAdapter.STATE_ON -> true
                        BluetoothAdapter.STATE_OFF -> false
                        else -> return
                    }
                    if (lastBluetoothOn != on) {
                        lastBluetoothOn = on
                        emitTransient(
                            SystemAlertType.BLUETOOTH,
                            title = if (on) "Bluetooth On" else "Bluetooth Off",
                            subtitle = if (on) "Ready to pair" else "Disconnected",
                            isPositive = on
                        )
                    }
                }
                ACTION_BT_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(EXTRA_BT_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        val connectedName = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                            ?.firstOrNull { it.isBluetoothOutput() }
                            ?.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                            ?: "Bluetooth Audio"
                        emitTransient(
                            SystemAlertType.BLUETOOTH,
                            title = connectedName,
                            subtitle = "Battery $level%",
                            isPositive = level > 15,
                            deviceName = connectedName,
                            batteryPercent = level
                        )
                    }
                }
                ACTION_WIFI_AP_STATE_CHANGED -> {
                    val state = intent.getIntExtra("wifi_state", -1)
                    val on = when (state) {
                        13 -> true
                        11 -> false
                        else -> return
                    }
                    if (lastHotspotOn != on) {
                        lastHotspotOn = on
                        emitTransient(
                            SystemAlertType.HOTSPOT,
                            title = if (on) "Hotspot Active" else "Hotspot Off",
                            subtitle = if (on) "Sharing network" else "Tethering stopped",
                            isPositive = on
                        )
                    }
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val dndOn = notificationManager?.currentInterruptionFilter !=
                        NotificationManager.INTERRUPTION_FILTER_ALL
                    if (lastDndActive != null && lastDndActive != dndOn) {
                        emitTransient(
                            SystemAlertType.DO_NOT_DISTURB,
                            title = if (dndOn) "Do Not Disturb On" else "Do Not Disturb Off",
                            subtitle = if (dndOn) "Alerts silenced" else "All alerts allowed",
                            isPositive = dndOn
                        )
                    }
                    lastDndActive = dndOn
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> emitTransient(
                    SystemAlertType.USB_DEVICE,
                    title = "USB Connected",
                    subtitle = "External USB accessory",
                    isPositive = true
                )
                UsbManager.ACTION_USB_DEVICE_DETACHED -> emitTransient(
                    SystemAlertType.USB_DEVICE,
                    title = "USB",
                    subtitle = "Removed",
                    isPositive = false
                )
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
                    if (mode != -1 && lastRingerMode != null && lastRingerMode != mode) {
                        val (label, positive) = when (mode) {
                            AudioManager.RINGER_MODE_NORMAL -> "Ring" to true
                            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate" to true
                            AudioManager.RINGER_MODE_SILENT -> "Silent" to false
                            else -> "Ring" to true
                        }
                        emitTransient(
                            SystemAlertType.RINGER_MODE,
                            title = label,
                            subtitle = "Ringer",
                            isPositive = positive
                        )
                    }
                    if (mode != -1) lastRingerMode = mode
                }
            }
        }
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (lastWifiConnected == false) {
                emitTransient(SystemAlertType.WIFI, "On", "Wi-Fi", true)
            }
            lastWifiConnected = true
        }

        override fun onLost(network: Network) {
            if (lastWifiConnected == true) {
                emitTransient(SystemAlertType.WIFI, "Off", "Wi-Fi", false)
            }
            lastWifiConnected = false
        }
    }

    private val mobileDataCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (lastMobileDataConnected == false) {
                emitTransient(SystemAlertType.MOBILE_DATA, "Data On", "Mobile", true)
            }
            lastMobileDataConnected = true
        }

        override fun onLost(network: Network) {
            if (lastMobileDataConnected == true) {
                emitTransient(SystemAlertType.MOBILE_DATA, "Data Off", "Mobile", false)
            }
            lastMobileDataConnected = false
        }
    }

    private val vpnCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (lastVpnConnected == false) {
                emitTransient(SystemAlertType.VPN, "VPN Connected", "Protected tunnel", true)
            }
            lastVpnConnected = true
        }

        override fun onLost(network: Network) {
            if (lastVpnConnected == true) {
                emitTransient(SystemAlertType.VPN, "VPN Disconnected", "Tunnel closed", false)
            }
            lastVpnConnected = false
        }
    }

    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val external = addedDevices?.firstOrNull { it.isExternalHeadset() } ?: return
            if (lastHeadphonesConnected != true) {
                lastHeadphonesConnected = true
                val deviceLabel = external.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                emitTransient(
                    type = SystemAlertType.HEADPHONES,
                    title = deviceLabel ?: "Audio Connected",
                    subtitle = if (deviceLabel != null) "Connected" else "Headphones active",
                    isPositive = true,
                    deviceName = deviceLabel
                )
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val removedHeadset = removedDevices?.any { it.isExternalHeadset() } == true
            val stillConnected = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.any { it.isExternalHeadset() } == true
            if (removedHeadset && !stillConnected && lastHeadphonesConnected == true) {
                lastHeadphonesConnected = false
                emitTransient(
                    SystemAlertType.HEADPHONES,
                    "Audio Disconnected",
                    "Speaker output",
                    false
                )
            }
        }
    }

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            checkBrightnessAndRotate()
        }
    }

    private val configCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            val dark = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            if (lastDarkMode != null && lastDarkMode != dark) {
                emitTransient(
                    SystemAlertType.DARK_MODE,
                    title = if (dark) "Dark Theme" else "Light Theme",
                    subtitle = if (dark) "Night mode active" else "Daylight mode active",
                    isPositive = dark
                )
            }
            lastDarkMode = dark
        }

        override fun onLowMemory() {}
    }

    fun setEventToggles(config: EventTogglesConfig) {
        toggles = config
        if (!config.lowBatteryEnabled && lowBatteryActive) {
            lowBatteryActive = false
            scope.launch { activitySink.removeActivity(LOW_BATTERY_ACTIVITY_ID) }
        }
    }

    fun start() {
        if (started) return
        started = true
        seedBaselines()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(ACTION_BT_BATTERY_LEVEL_CHANGED)
            addAction(ACTION_WIFI_AP_STATE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)

        runCatching {
            val wifiReq = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            connectivityManager?.registerNetworkCallback(wifiReq, wifiCallback)

            val mobileReq = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()
            connectivityManager?.registerNetworkCallback(mobileReq, mobileDataCallback)

            val vpnReq = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                .build()
            connectivityManager?.registerNetworkCallback(vpnReq, vpnCallback)
        }

        audioManager?.registerAudioDeviceCallback(audioCallback, mainHandler)
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
            false,
            settingsObserver
        )
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
            false,
            settingsObserver
        )
        context.registerComponentCallbacks(configCallbacks)
    }

    fun stop() {
        if (!started) return
        started = false
        transientClearJob?.cancel()
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { connectivityManager?.unregisterNetworkCallback(wifiCallback) }
        runCatching { connectivityManager?.unregisterNetworkCallback(mobileDataCallback) }
        runCatching { connectivityManager?.unregisterNetworkCallback(vpnCallback) }
        runCatching { audioManager?.unregisterAudioDeviceCallback(audioCallback) }
        runCatching { context.contentResolver.unregisterContentObserver(settingsObserver) }
        runCatching { context.unregisterComponentCallbacks(configCallbacks) }
        lowBatteryActive = false
        scope.launch {
            activitySink.removeActivity(LOW_BATTERY_ACTIVITY_ID)
            activitySink.removeActivity(SYSTEM_ALERT_ACTIVITY_ID)
        }
    }

    private fun seedBaselines() {
        val activeNet = connectivityManager?.activeNetwork
        val caps = connectivityManager?.getNetworkCapabilities(activeNet)
        lastWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        lastMobileDataConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        lastVpnConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        lastHeadphonesConnected = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.any { it.isExternalHeadset() } == true
        lastRingerMode = runCatching { audioManager?.ringerMode }.getOrNull()
        lastDarkMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        lastDndActive = notificationManager?.currentInterruptionFilter !=
            NotificationManager.INTERRUPTION_FILTER_ALL
        lastBrightnessMode = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrNull()
        lastAutoRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION)
        }.getOrNull()
    }

    private fun checkBrightnessAndRotate() {
        val brightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrNull()
        if (brightness != null && lastBrightnessMode != null && brightness != lastBrightnessMode) {
            val adaptive = brightness == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            emitTransient(
                SystemAlertType.ADAPTIVE_BRIGHTNESS,
                title = if (adaptive) "Adaptive Brightness On" else "Manual Brightness",
                subtitle = if (adaptive) "Auto-adjusting display" else "Fixed brightness",
                isPositive = adaptive
            )
        }
        lastBrightnessMode = brightness

        val rotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION)
        }.getOrNull()
        if (rotate != null && lastAutoRotate != null && rotate != lastAutoRotate) {
            val auto = rotate == 1
            emitTransient(
                SystemAlertType.AUTO_ROTATE,
                title = if (auto) "Auto-Rotate On" else "Rotation Locked",
                subtitle = if (auto) "Screen follows orientation" else "Portrait locked",
                isPositive = auto
            )
        }
        lastAutoRotate = rotate
    }

    private fun handleBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100) / scale else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val shouldWarnLow = toggles.lowBatteryEnabled && !isCharging && pct in 1..15
        if (shouldWarnLow && !lowBatteryActive) {
            lowBatteryActive = true
            scope.launch {
                activitySink.upsertActivity(
                    LiveActivity(
                        id = LOW_BATTERY_ACTIVITY_ID,
                        source = ActivitySource.CHARGING,
                        priority = ActivityPriority.HIGH,
                        title = "Low Battery • $pct%",
                        subtitle = "Connect charger",
                        systemAlert = SystemAlertPayload(
                            eventType = SystemAlertType.LOW_BATTERY,
                            title = "Low Battery • $pct%",
                            subtitle = "Connect charger",
                            isPositive = false
                        ),
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        } else if (!shouldWarnLow && lowBatteryActive) {
            lowBatteryActive = false
            scope.launch { activitySink.removeActivity(LOW_BATTERY_ACTIVITY_ID) }
        }
    }

    private fun emitTransient(
        type: SystemAlertType,
        title: String,
        subtitle: String,
        isPositive: Boolean,
        deviceName: String? = null,
        batteryPercent: Int? = null
    ) {
        if (!toggles.isSystemAlertEnabled(type)) return
        transientClearJob?.cancel()
        scope.launch {
            activitySink.upsertActivity(
                LiveActivity(
                    id = SYSTEM_ALERT_ACTIVITY_ID,
                    source = ActivitySource.SYSTEM,
                    priority = ActivityPriority.HIGH,
                    title = title,
                    subtitle = subtitle,
                    systemAlert = SystemAlertPayload(
                        eventType = type,
                        title = title,
                        subtitle = subtitle,
                        isPositive = isPositive,
                        deviceName = deviceName,
                        batteryPercent = batteryPercent
                    ),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        transientClearJob = scope.launch {
            delay(3_500L)
            activitySink.removeActivity(SYSTEM_ALERT_ACTIVITY_ID)
        }
    }

    private fun AudioDeviceInfo.isBluetoothOutput(): Boolean = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> true
        else -> false
    }

    private fun AudioDeviceInfo.isExternalHeadset(): Boolean = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }

    companion object {
        private const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        private const val ACTION_BT_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
        val SYSTEM_ALERT_ACTIVITY_ID = ActivityId("system:alert")
        val LOW_BATTERY_ACTIVITY_ID = ActivityId("battery:low")
    }
}
