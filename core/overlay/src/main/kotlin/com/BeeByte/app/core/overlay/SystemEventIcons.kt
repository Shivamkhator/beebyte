package com.BeeByte.app.core.overlay

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AirplanemodeInactive
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.WifiTetheringOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.BeeByte.app.core.model.SystemAlertType

/**
 * Official Android Material vector icons for all supported Live Activity and System Event alerts.
 */
@Composable
fun SystemEventIcon(
    type: SystemAlertType,
    color: Color,
    size: Dp = 18.dp,
    isPositive: Boolean = true,
    stateHint: String = "",
    modifier: Modifier = Modifier
) {
    val vector = when (type) {
        SystemAlertType.WIFI -> if (isPositive) Icons.Rounded.Wifi else Icons.Rounded.WifiOff
        SystemAlertType.MOBILE_DATA ->
            if (isPositive) Icons.Rounded.SignalCellularAlt else Icons.Rounded.SignalCellularOff
        SystemAlertType.BLUETOOTH ->
            if (isPositive) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled
        SystemAlertType.RINGER_MODE -> {
            val lower = stateHint.lowercase()
            when {
                lower.contains("vibrate") -> Icons.Rounded.Vibration
                lower.contains("silent") || !isPositive -> Icons.Rounded.NotificationsOff
                else -> Icons.Rounded.VolumeUp
            }
        }
        SystemAlertType.HEADPHONES -> Icons.Rounded.Headphones
        SystemAlertType.AIRPLANE_MODE ->
            if (isPositive) Icons.Rounded.AirplanemodeInactive else Icons.Rounded.AirplanemodeActive
        SystemAlertType.HOTSPOT ->
            if (isPositive) Icons.Rounded.WifiTethering else Icons.Rounded.WifiTetheringOff
        SystemAlertType.VPN -> Icons.Rounded.VpnKey
        SystemAlertType.DO_NOT_DISTURB -> Icons.Rounded.DoNotDisturbOn
        SystemAlertType.ADAPTIVE_BRIGHTNESS ->
            if (isPositive) Icons.Rounded.BrightnessAuto else Icons.Rounded.BrightnessMedium
        SystemAlertType.DARK_MODE ->
            if (isPositive) Icons.Rounded.DarkMode else Icons.Rounded.LightMode
        SystemAlertType.AUTO_ROTATE ->
            if (isPositive) Icons.Rounded.ScreenRotation else Icons.Rounded.ScreenLockRotation
        SystemAlertType.USB_DEVICE -> Icons.Rounded.Usb
        SystemAlertType.LOW_BATTERY -> Icons.Rounded.BatteryAlert
    }

    Icon(
        imageVector = vector,
        contentDescription = type.name,
        tint = color,
        modifier = modifier.size(size)
    )
}

@Composable
fun ChargingBoltGlyph(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.Bolt,
        contentDescription = "Charging",
        tint = color,
        modifier = modifier.size(size)
    )
}

@Composable
fun FlashlightGlyph(
    color: Color,
    size: Dp,
    isOn: Boolean = true,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = if (isOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
        contentDescription = "Flashlight",
        tint = color,
        modifier = modifier.size(size)
    )
}
