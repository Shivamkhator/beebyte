package com.BeeByte.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.BeeByte.app.core.designsystem.BeeByteTheme
import com.BeeByte.app.core.model.FlashlightState
import com.BeeByte.app.core.model.IslandUiState
import com.BeeByte.app.core.model.OverlayPermissionState
import com.BeeByte.app.core.model.OverlayServiceStatus
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun eventsScreenShowsLivePreviewMasterButtonAndConfigurationDrawers() {
        composeRule.setContent {
            BeeByteTheme(darkTheme = true) {
                EventsScreen(
                    state = HomeUiState(
                        permissions = OverlayPermissionState(
                            canDrawOverlays = true,
                            notificationListenerEnabled = true
                        ),
                        islandState = IslandUiState(
                            serviceStatus = OverlayServiceStatus.RUNNING
                        ),
                        flashlight = FlashlightState(
                            isAvailable = true,
                            supportsBrightness = true,
                            maxStrengthLevel = 45,
                            isOn = false,
                            brightnessPercent = 0
                        )
                    ),
                    onToggleOverlay = {},
                    onToggleFlashlight = {},
                    onFlashlightBrightnessChange = {},
                    onEventTogglesChange = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_title_text").assertIsDisplayed()
        composeRule.onNodeWithText("BeeByte").assertIsDisplayed()
        composeRule.onNodeWithText("Preview").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_expand_toggle_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Battery").assertIsDisplayed()
        composeRule.onNodeWithText("Navigation").assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_toggle_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_configuration").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("drawer_live_activities").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_system").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun eventsScreenDisablesOverlaySwitchWhenPermissionsMissing() {
        composeRule.setContent {
            BeeByteTheme(darkTheme = true) {
                EventsScreen(
                    state = HomeUiState(
                        permissions = OverlayPermissionState(
                            canDrawOverlays = false,
                            notificationListenerEnabled = false
                        )
                    ),
                    onToggleOverlay = {},
                    onToggleFlashlight = {},
                    onFlashlightBrightnessChange = {},
                    onEventTogglesChange = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overlay_toggle_switch").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun appearancePageDisplaysAllUnifiedDrawersAndLockToggle() {
        composeRule.setContent {
            BeeByteTheme(darkTheme = true) {
                AppearanceScreen(
                    state = HomeUiState(),
                    installedApps = emptyList(),
                    onHorizontalOffsetChange = {},
                    onVerticalOffsetChange = {},
                    onResetPosition = {},
                    onWidthPercentChange = {},
                    onCompactHeightChange = {},
                    onExpandedWidthDpChange = {},
                    onExpandedHeightDpChange = {},
                    onAutoCollapseChange = {},
                    onLockToCameraOrientationChange = {},
                    onCameraEnabledChange = {},
                    onCameraDiameterChange = {},
                    onCameraOffsetXChange = {},
                    onCameraOffsetYChange = {},
                    onResetCamera = {},
                    onGestureConfigChange = {},
                    onTogglePetShortcut = {},
                    onClearPetShortcuts = {},
                    onResetAppearance = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("appearance_title_text").assertIsDisplayed()
        composeRule.onNodeWithText("BeeByte").assertIsDisplayed()
        composeRule.onNodeWithTag("lock_appearance_button").assertIsDisplayed()
        composeRule.onNodeWithTag("reset_appearance_button").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_camera_cutout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_app_shortcuts").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_position").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("horizontal_position_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vertical_position_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_size").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("capsule_width_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_gestures").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_visibility_rules").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun permissionsPageDisplaysAllFourSystemSetupRows() {
        composeRule.setContent {
            BeeByteTheme(darkTheme = true) {
                PermissionsScreen(
                    permissions = OverlayPermissionState(
                        canDrawOverlays = false,
                        notificationListenerEnabled = false,
                        accessibilityOverlayEnabled = false,
                        batteryOptimizationIgnored = false
                    ),
                    onRequestAccessibilityOverlay = {},
                    onRequestOverlayPermission = {},
                    onRequestMediaAccess = {},
                    onRequestBatteryOptimization = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Permissions").assertIsDisplayed()
        composeRule.onNodeWithTag("grant_accessibility_button").assertIsDisplayed()
        composeRule.onNodeWithTag("grant_overlay_button").assertIsDisplayed()
        composeRule.onNodeWithTag("grant_media_button").assertIsDisplayed()
        composeRule.onNodeWithTag("grant_battery_button").assertIsDisplayed()
    }
}
