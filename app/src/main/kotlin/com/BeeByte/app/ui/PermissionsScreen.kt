package com.BeeByte.app.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.designsystem.BeeByteSpacing
import com.BeeByte.app.core.model.OverlayPermissionState

/**
 * Simple Permissions setup page. Automatically hidden once all permissions are granted.
 */
@Composable
fun PermissionsScreen(
    permissions: OverlayPermissionState,
    onRequestAccessibilityOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestMediaAccess: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BeeByteSpacing.lg, vertical = BeeByteSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color(0xFF122623)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = BeeByteColors.Mint,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Permissions",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Allow BeeByte to show above the status bar and read live events.",
            style = MaterialTheme.typography.bodyMedium,
            color = BeeByteColors.DarkOnSurfaceMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111318)),
            border = BorderStroke(1.dp, Color(0xFF20242E))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PermissionItemRow(
                    title = "Accessibility",
                    description = "Show BeeByte above the status bar",
                    accentBg = Color(0xFF142A32),
                    accentFg = Color(0xFF78C6CE),
                    granted = permissions.accessibilityOverlayEnabled,
                    buttonTag = "grant_accessibility_button",
                    icon = Icons.Rounded.AccessibilityNew,
                    onClick = onRequestAccessibilityOverlay
                )

                HorizontalDivider(color = Color(0xFF1E222B))

                PermissionItemRow(
                    title = "BeeByte window",
                    description = "Allow BeeByte above other apps",
                    accentBg = Color(0xFF2A2112),
                    accentFg = BeeByteColors.Honey,
                    granted = permissions.canDrawOverlays,
                    buttonTag = "grant_overlay_button",
                    icon = Icons.Rounded.Layers,
                    onClick = onRequestOverlayPermission
                )

                HorizontalDivider(color = Color(0xFF1E222B))

                PermissionItemRow(
                    title = "Notification access",
                    description = "Media, calls, maps, timers & messages",
                    accentBg = Color(0xFF142438),
                    accentFg = BeeByteColors.Azure,
                    granted = permissions.notificationListenerEnabled,
                    buttonTag = "grant_media_button",
                    icon = Icons.Rounded.Notifications,
                    onClick = onRequestMediaAccess
                )

                HorizontalDivider(color = Color(0xFF1E222B))

                PermissionItemRow(
                    title = "Background use",
                    description = "Keep BeeByte running reliably",
                    accentBg = Color(0xFF102A21),
                    accentFg = BeeByteColors.Mint,
                    granted = permissions.batteryOptimizationIgnored,
                    buttonTag = "grant_battery_button",
                    icon = Icons.Rounded.BatteryChargingFull,
                    onClick = onRequestBatteryOptimization
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OemSurvivalGuideCard()

        Spacer(modifier = Modifier.height(92.dp))
    }
}

@Composable
private fun OemSurvivalGuideCard() {
    val manufacturer = Build.MANUFACTURER.orEmpty()
    val lower = manufacturer.lowercase()
    val (title, tips) = when {
        lower.contains("xiaomi") || lower.contains("redmi") || lower.contains("poco") ->
            "Xiaomi / HyperOS Tip" to
                "Enable Autostart in App Info, set Battery to 'No restrictions', and lock BeeByte in Recents."
        lower.contains("samsung") ->
            "Samsung One UI Tip" to
                "Set Battery to 'Unrestricted' and keep BeeByte out of Sleeping apps."
        lower.contains("oppo") || lower.contains("realme") || lower.contains("oneplus") ->
            "ColorOS / OxygenOS Tip" to
                "Allow Background activity and Auto-launch in App battery settings."
        lower.contains("vivo") || lower.contains("iqoo") ->
            "FuntouchOS / OriginOS Tip" to
                "Allow High background power usage and Autostart in iManager."
        else ->
            "${manufacturer.ifBlank { "Device" }} Tip" to
                "Keep background use unrestricted so Android does not pause the island."
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111318)),
        border = BorderStroke(1.dp, Color(0xFF20242E))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BeeByteColors.Honey
            )
            Text(
                text = tips,
                style = MaterialTheme.typography.bodySmall,
                color = BeeByteColors.DarkOnSurfaceMuted
            )
        }
    }
}

@Composable
private fun PermissionItemRow(
    title: String,
    description: String,
    accentBg: Color,
    accentFg: Color,
    granted: Boolean,
    buttonTag: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp)
            .testTag(buttonTag),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accentBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentFg,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = BeeByteColors.DarkOnSurfaceMuted
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (granted) accentFg.copy(alpha = 0.16f) else Color(0xFF1F232C)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (granted) BeeByteColors.Mint else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
