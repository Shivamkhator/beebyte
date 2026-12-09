package com.BeeByte.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.designsystem.BeeByteTheme
import com.BeeByte.app.ui.AppearanceScreen
import com.BeeByte.app.ui.EventsScreen
import com.BeeByte.app.ui.MainViewModel
import com.BeeByte.app.ui.PermissionsScreen
import dagger.hilt.android.AndroidEntryPoint

private enum class AppTab(val label: String, val tag: String) {
    EVENTS("BeeByte", "tab_events"),
    APPEARANCE("Appearance", "tab_appearance"),
    PERMISSIONS("Permissions", "tab_permissions")
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            val allPermissionsComplete = uiState.permissions.isEssentialReady &&
                uiState.permissions.batteryOptimizationIgnored
            val tabs = if (allPermissionsComplete) {
                listOf(AppTab.EVENTS, AppTab.APPEARANCE)
            } else {
                AppTab.entries
            }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })

            LaunchedEffect(tabs.size) {
                if (pagerState.currentPage >= tabs.size) {
                    pagerState.scrollToPage(0)
                }
            }

            BackHandler(enabled = pagerState.currentPage != 0) {
                scope.launch { pagerState.animateScrollToPage(0) }
            }

            val permissionsMissing = !allPermissionsComplete
            val selectedTab = tabs.getOrElse(pagerState.currentPage) { AppTab.EVENTS }

            BeeByteTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .statusBarsPadding()
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { pageIndex ->
                        when (tabs[pageIndex]) {
                            AppTab.EVENTS -> EventsScreen(
                                state = uiState,
                                installedApps = installedApps,
                                onToggleOverlay = viewModel::setOverlayEnabled,
                                onToggleFlashlight = viewModel::toggleFlashlight,
                                onFlashlightBrightnessChange = viewModel::setFlashlightBrightness,
                                onChargingDisplayModeChange = viewModel::updateChargingDisplayMode,
                                onEventTogglesChange = viewModel::updateEventToggles,
                                onMovePriority = viewModel::movePriorityItem,
                                onResetPriority = viewModel::resetPriorityOrder,
                                onNotificationAllowlistModeChange = viewModel::setNotificationAllowlistMode,
                                onToggleFilteredNotificationPackage = viewModel::toggleFilteredNotificationPackage
                            )
                            AppTab.APPEARANCE -> AppearanceScreen(
                                state = uiState,
                                installedApps = installedApps,
                                onHorizontalOffsetChange = viewModel::updateHorizontalOffset,
                                onVerticalOffsetChange = viewModel::updateVerticalOffset,
                                onLandscapeHorizontalOffsetChange = viewModel::updateLandscapeHorizontalOffset,
                                onLandscapeVerticalOffsetChange = viewModel::updateLandscapeVerticalOffset,
                                onExpandedHorizontalOffsetChange = viewModel::updateExpandedHorizontalOffset,
                                onExpandedVerticalOffsetChange = viewModel::updateExpandedVerticalOffset,
                                onResetPosition = viewModel::resetPositionOffset,
                                onWidthPercentChange = viewModel::updateWidthPercent,
                                onCompactHeightChange = viewModel::updateCompactHeightDp,
                                onExpandedWidthDpChange = viewModel::updateExpandedWidthDp,
                                onExpandedHeightDpChange = viewModel::updateExpandedHeightDp,
                                onAutoCollapseChange = viewModel::updateAutoCollapseSeconds,
                                onLockToCameraOrientationChange = viewModel::updateLockToCameraOrientation,
                                onHideInFullscreenChange = viewModel::updateHideInFullscreen,
                                onHideOnLockScreenChange = viewModel::updateHideOnLockScreen,
                                onAppearanceLockedChange = viewModel::updateAppearanceLocked,
                                onToggleHiddenOverlayPackage = viewModel::toggleHiddenOverlayPackage,
                                onCameraEnabledChange = viewModel::updateCameraEnabled,
                                onCameraDiameterChange = viewModel::updateCameraDiameterDp,
                                onCameraOffsetXChange = viewModel::updateCameraOffsetXDp,
                                onCameraOffsetYChange = viewModel::updateCameraOffsetYDp,
                                onAutoDetectCamera = viewModel::autoDetectCameraCutout,
                                onResetCamera = viewModel::resetCameraCutout,
                                onGestureConfigChange = viewModel::updateGestureConfig,
                                onTogglePetShortcut = viewModel::togglePetShortcut,
                                onClearPetShortcuts = viewModel::clearPetShortcuts,
                                onResetAppearance = viewModel::resetAppearanceConfig
                            )
                            AppTab.PERMISSIONS -> PermissionsScreen(
                                permissions = uiState.permissions,
                                onRequestAccessibilityOverlay = ::openAccessibilitySettings,
                                onRequestOverlayPermission = ::openOverlaySettings,
                                onRequestMediaAccess = ::openNotificationListenerSettings,
                                onRequestBatteryOptimization = ::openBatteryOptimizationSettings
                            )
                        }
                    }

                    BeeByteFloatingPillBar(
                        selected = selectedTab,
                        tabs = tabs,
                        showPermissionsAlertDot = permissionsMissing,
                        onSelect = { tab ->
                            val idx = tabs.indexOf(tab)
                            if (idx >= 0) {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 44.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun openNotificationListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openBatteryOptimizationSettings() {
        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

@Composable
private fun BeeByteFloatingPillBar(
    selected: AppTab,
    tabs: List<AppTab>,
    showPermissionsAlertDot: Boolean,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(percent = 50), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(percent = 50))
            .background(Color(0xEB151821))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(percent = 50))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                val tint = if (isSelected) BeeByteColors.Honey else Color(0xFF8C94A4)
                val icon = when (tab) {
                    AppTab.EVENTS -> Icons.Rounded.Home
                    AppTab.APPEARANCE -> Icons.Rounded.Tune
                    AppTab.PERMISSIONS -> Icons.Rounded.Shield
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (isSelected) Color(0xFF232734) else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) { onSelect(tab) }
                        .padding(vertical = 12.dp)
                        .testTag(tab.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.size(26.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                        if (tab == AppTab.PERMISSIONS && showPermissionsAlertDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(BeeByteColors.Coral)
                            )
                        }
                    }
                }
            }
        }
    }
}
