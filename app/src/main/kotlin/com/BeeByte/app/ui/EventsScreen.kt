package com.BeeByte.app.ui

import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.designsystem.BeeByteSpacing
import com.BeeByte.app.core.designsystem.RulerTickSlider
import com.BeeByte.app.core.designsystem.WavySlider
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.CallActivityPayload
import com.BeeByte.app.core.model.ChargingActivityPayload
import com.BeeByte.app.core.model.ChargingDisplayMode
import com.BeeByte.app.core.model.EventTogglesConfig
import com.BeeByte.app.core.model.IslandAppearanceConfig
import com.BeeByte.app.core.model.IslandPresentationMode
import com.BeeByte.app.core.model.IslandUiState
import com.BeeByte.app.core.model.LiveActivity
import com.BeeByte.app.core.model.MediaActivityPayload
import com.BeeByte.app.core.model.NavigationActivityPayload
import com.BeeByte.app.core.model.NavigationManeuver
import com.BeeByte.app.core.model.NotificationActionSpec
import com.BeeByte.app.core.model.OverlayServiceStatus
import com.BeeByte.app.core.model.SystemAlertType
import com.BeeByte.app.core.overlay.CachedShortcutApp
import com.BeeByte.app.core.overlay.ChargingBoltGlyph
import com.BeeByte.app.core.overlay.FlashlightGlyph
import com.BeeByte.app.core.overlay.IslandOverlayContent
import com.BeeByte.app.core.overlay.SystemEventIcon
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class PreviewCategory(val label: String) {
    DEFAULT("Default"),
    MEDIA("Media"),
    MAPS("Navigation"),
    CHARGING("Battery")
}

@Composable
fun EventsScreen(
    state: HomeUiState,
    installedApps: List<CachedShortcutApp> = emptyList(),
    onToggleOverlay: (Boolean) -> Unit,
    onToggleFlashlight: () -> Unit,
    onFlashlightBrightnessChange: (Int) -> Unit,
    onChargingDisplayModeChange: (ChargingDisplayMode) -> Unit = {},
    onEventTogglesChange: (EventTogglesConfig) -> Unit,
    onMovePriority: (ActivitySource, Int) -> Unit = { _, _ -> },
    onResetPriority: () -> Unit = {},
    onNotificationAllowlistModeChange: (Boolean) -> Unit = {},
    onToggleFilteredNotificationPackage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val canEnableOverlay = state.permissions.isCoreReady
    val isOverlayOn = state.islandState.serviceStatus == OverlayServiceStatus.RUNNING

    var selectedPreview by rememberSaveable { mutableStateOf(PreviewCategory.DEFAULT) }
    var previewExpanded by rememberSaveable { mutableStateOf(false) }

    // Two-level drawers: all collapsed by default.
    var configurationOpen by rememberSaveable { mutableStateOf(false) }
    var activitiesOpen by rememberSaveable { mutableStateOf(false) }
    var systemOpen by rememberSaveable { mutableStateOf(false) }
    var showNotifAppFilterDialog by remember { mutableStateOf(false) }

    val t = state.eventToggles
    val canPreviewExpand = true
    val previewUiState = remember(selectedPreview, previewExpanded, state) {
        buildPreviewState(
            category = selectedPreview,
            expanded = previewExpanded,
            baseState = state
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BeeByteSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Pro BeeByte wordmark + inline Green/Red power toggle on right
        val powerAccent = if (isOverlayOn && canEnableOverlay) BeeByteColors.Mint else Color(0xFFEF4444)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeeByteWordmark(modifier = Modifier.testTag("home_title_text"))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isOverlayOn && canEnableOverlay) Color(0xFF0B2218) else Color(0xFF230E11)
                    )
                    .border(
                        width = 1.6.dp,
                        color = if (canEnableOverlay) powerAccent else powerAccent.copy(alpha = 0.42f),
                        shape = CircleShape
                    )
                    .clickable(
                        enabled = canEnableOverlay,
                        role = Role.Switch
                    ) { onToggleOverlay(!isOverlayOn) }
                    .testTag("overlay_toggle_switch"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = when {
                        !canEnableOverlay -> "Setup required"
                        isOverlayOn -> "Turn off BeeByte"
                        else -> "Turn on BeeByte"
                    },
                    tint = if (canEnableOverlay) powerAccent else powerAccent.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Simple high-contrast Preview Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1015)),
            border = BorderStroke(1.dp, Color(0xFF20242E))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelLarge,
                        color = BeeByteColors.DarkOnSurfaceMuted,
                        fontWeight = FontWeight.SemiBold
                    )

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (previewExpanded) BeeByteColors.Honey.copy(alpha = 0.16f) else Color(0xFF171A21))
                            .border(
                                1.dp,
                                if (previewExpanded) BeeByteColors.Honey.copy(alpha = 0.45f) else Color(0xFF262A36),
                                CircleShape
                            )
                            .clickable(role = Role.Button) { previewExpanded = !previewExpanded }
                            .testTag("preview_expand_toggle_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (previewExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = if (previewExpanded) "Collapse preview" else "Expand preview",
                            tint = if (previewExpanded) BeeByteColors.Honey else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                val density = LocalDensity.current.density
                val context = LocalContext.current
                val fallbackScreenDp = LocalConfiguration.current.screenWidthDp
                val capturedExpandedWidthPx = remember(context, density, fallbackScreenDp) {
                    val wm = context.getSystemService(WindowManager::class.java)
                    val px = wm?.maximumWindowMetrics?.bounds?.width()
                        ?: (fallbackScreenDp * density).roundToInt()
                    minOf(px, 1024).coerceAtLeast((IslandAppearanceConfig.MIN_EXPANDED_WIDTH_DP * density).roundToInt())
                }
                val isPreviewExpanded = previewExpanded && canPreviewExpand
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(durationMillis = 240, easing = FastOutSlowInEasing))
                        .padding(vertical = 4.dp),
                    contentAlignment = if (isPreviewExpanded) Alignment.TopCenter else Alignment.Center
                ) {
                    val stageMaxWidthDp = (constraints.maxWidth / density).roundToInt().coerceAtLeast(220)
                    val capturedExpandedDp = (capturedExpandedWidthPx / density).roundToInt()
                    val previewExpandedWidthDp = capturedExpandedDp.coerceIn(220, stageMaxWidthDp)
                    IslandOverlayContent(
                        uiState = previewUiState,
                        mediaArtwork = null,
                        expandedWidthDp = previewExpandedWidthDp,
                        maxCompactWidthDp = (stageMaxWidthDp - 16).coerceAtLeast(160),
                        onExpand = { if (canPreviewExpand) previewExpanded = true },
                        onCollapse = { previewExpanded = false },
                        onCycleActivity = {},
                        onGestureAction = { _, _ -> },
                        onInteraction = {},
                        onOpenApp = {},
                        onLaunchShortcut = { previewExpanded = false },
                        onMediaPrev = {},
                        onMediaPlayPause = {},
                        onMediaNext = {},
                        onMediaSeek = {},
                        onFlashlightToggle = {},
                        onFlashlightBrightnessChange = {},
                        onFlashlightTurnOff = { previewExpanded = false },
                        fillContainer = false,
                        isLiveOverlay = false,
                        showCameraCalibrationRing = false
                    )
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreviewCategory.entries.forEach { cat ->
                            val selected = selectedPreview == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(if (selected) BeeByteColors.Honey else Color(0xFF171A21))
                                    .clickable { selectedPreview = cat }
                                    .padding(horizontal = 13.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = cat.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) BeeByteColors.HoneyDarkText else Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Level-1 Drawer: Activities (renamed from Configuration)
        val enabledTotal = countEnabledActivities(t) + countEnabledSystem(t)
        CollapsibleDrawerCard(
            title = "Activities",
            summaryText = "$enabledTotal/23",
            expanded = configurationOpen,
            onToggle = { configurationOpen = !configurationOpen },
            headerTag = "drawer_configuration",
            leadingIcon = Icons.Rounded.Apps,
            iconTint = BeeByteColors.Honey
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Level-2 Drawer 1: Events (priority list + event toggles)
                CollapsibleDrawerCard(
                    title = "Events",
                    summaryText = "${countEnabledActivities(t)}/10",
                    expanded = activitiesOpen,
                    onToggle = { activitiesOpen = !activitiesOpen },
                    headerTag = "drawer_live_activities",
                    actionIcon = Icons.Rounded.RestartAlt,
                    actionContentDescription = "Reset order",
                    onAction = onResetPriority,
                    containerColor = Color(0xFF0B0D11)
                ) {
                    state.priorityOrder.forEachIndexed { index, source ->
                        if (index > 0) {
                            HorizontalDivider(color = Color(0xFF1C2029))
                        }
                        when (source) {
                            ActivitySource.CALL -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Calls",
                                checked = t.callsEnabled,
                                accent = BeeByteColors.Mint,
                                vector = Icons.Rounded.Call,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(callsEnabled = it)) }
                            )
                            ActivitySource.TIMER -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Timers",
                                checked = t.timerEnabled,
                                accent = BeeByteColors.Honey,
                                vector = Icons.Rounded.Timer,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(timerEnabled = it)) }
                            )
                            ActivitySource.NAVIGATION -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Maps",
                                checked = t.navigationEnabled,
                                accent = BeeByteColors.Azure,
                                vector = Icons.Rounded.Navigation,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(navigationEnabled = it)) }
                            )
                            ActivitySource.DOWNLOAD -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Deliveries",
                                checked = t.progressEnabled,
                                accent = Color(0xFFF97316),
                                vector = Icons.Rounded.LocalShipping,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(progressEnabled = it)) }
                            )
                            ActivitySource.NOTIFICATION -> PriorityCustomToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Messages",
                                checked = t.notificationsEnabled,
                                accent = BeeByteColors.Azure,
                                icon = { c ->
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = "Messages",
                                        tint = c,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                extraChipIcon = if (t.notificationsEnabled) Icons.Rounded.FilterList else null,
                                extraChipCount = if (t.notificationsEnabled && t.filteredNotificationPackages.isNotEmpty()) {
                                    t.filteredNotificationPackages.size
                                } else null,
                                onExtraChipClick = if (t.notificationsEnabled) {
                                    { showNotifAppFilterDialog = true }
                                } else null,
                                extraChipContentDescription = "Filter apps",
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(notificationsEnabled = it)) }
                            )
                            ActivitySource.MEDIA -> PriorityVectorToggleRow(
                                rank = index + 1,
                                total = state.priorityOrder.size,
                                title = "Media",
                                checked = t.mediaEnabled,
                                accent = Color(0xFF4ADE80),
                                vector = Icons.Rounded.MusicNote,
                                onMoveUp = { onMovePriority(source, -1) },
                                onMoveDown = { onMovePriority(source, 1) },
                                onCheckedChange = { onEventTogglesChange(t.copy(mediaEnabled = it)) }
                            )
                            ActivitySource.CHARGING -> Column(modifier = Modifier.fillMaxWidth()) {
                                PriorityCustomToggleRow(
                                    rank = index + 1,
                                    total = state.priorityOrder.size,
                                    title = "Battery",
                                    checked = t.chargingEnabled,
                                    accent = BeeByteColors.Mint,
                                    icon = { c -> ChargingBoltGlyph(color = c, size = 16.dp) },
                                    onMoveUp = { onMovePriority(source, -1) },
                                    onMoveDown = { onMovePriority(source, 1) },
                                    onCheckedChange = { onEventTogglesChange(t.copy(chargingEnabled = it)) }
                                )
                                HorizontalDivider(color = Color(0xFF171A21))
                                VectorEventToggleRow(
                                    title = "Stay on while charging",
                                    checked = state.appearanceConfig.chargingDisplayMode == ChargingDisplayMode.ALWAYS_WHILE_CHARGING,
                                    accent = BeeByteColors.Mint,
                                    vector = Icons.Rounded.BatteryChargingFull,
                                    leadingIndent = true
                                ) { stayOn ->
                                    onChargingDisplayModeChange(
                                        if (stayOn) ChargingDisplayMode.ALWAYS_WHILE_CHARGING else ChargingDisplayMode.BRIEF_5S
                                    )
                                }
                                HorizontalDivider(color = Color(0xFF171A21))
                                SystemIconToggleRow(
                                    title = "Low battery alerts",
                                    type = SystemAlertType.LOW_BATTERY,
                                    accent = BeeByteColors.Coral,
                                    checked = t.lowBatteryEnabled,
                                    leadingIndent = true
                                ) {
                                    onEventTogglesChange(t.copy(lowBatteryEnabled = it))
                                }
                            }
                            ActivitySource.SYSTEM, ActivitySource.PLUGIN -> Column(modifier = Modifier.fillMaxWidth()) {
                                PriorityCustomToggleRow(
                                    rank = index + 1,
                                    total = state.priorityOrder.size,
                                    title = "Flashlight",
                                    checked = t.flashlightEnabled,
                                    accent = BeeByteColors.Honey,
                                    icon = { c ->
                                        FlashlightGlyph(
                                            color = c,
                                            size = 16.dp,
                                            isOn = state.flashlight.isOn
                                        )
                                    },
                                    extraChipIcon = if (t.flashlightEnabled && state.flashlight.isAvailable) {
                                        Icons.Rounded.PowerSettingsNew
                                    } else null,
                                    onExtraChipClick = if (t.flashlightEnabled && state.flashlight.isAvailable) {
                                        onToggleFlashlight
                                    } else null,
                                    extraChipContentDescription = if (state.flashlight.isOn) "Turn off flashlight" else "Turn on flashlight",
                                    extraChipTag = "home_flashlight_toggle",
                                    extraChipActive = state.flashlight.isOn,
                                    onMoveUp = { onMovePriority(source, -1) },
                                    onMoveDown = { onMovePriority(source, 1) },
                                    onCheckedChange = { onEventTogglesChange(t.copy(flashlightEnabled = it)) }
                                )
                                if (t.flashlightEnabled && state.flashlight.isOn && state.flashlight.supportsBrightness) {
                                    RulerTickSlider(
                                        value = state.flashlight.brightnessPercent.toFloat(),
                                        onValueChange = { onFlashlightBrightnessChange(it.roundToInt()) },
                                        valueRange = 0f..100f,
                                        step = 1f,
                                        tickCount = 41,
                                        height = 50.dp,
                                        activeColor = Color(0xFFFF9F0A),
                                        inactiveColor = Color(0xFF333640),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                            .testTag("home_flashlight_slider")
                                    )
                                }
                                HorizontalDivider(color = Color(0xFF171A21))
                                VectorEventToggleRow(
                                    title = "Screen recording",
                                    checked = t.screenRecordingEnabled,
                                    accent = BeeByteColors.Coral,
                                    vector = Icons.Rounded.FiberManualRecord,
                                    leadingIndent = true
                                ) {
                                    onEventTogglesChange(t.copy(screenRecordingEnabled = it))
                                }
                            }
                        }
                    }
                }

                // Level-2 Drawer 2: System (combined Connectivity + Device & Sound)
                CollapsibleDrawerCard(
                    title = "System",
                    summaryText = "${countEnabledSystem(t)}/13",
                    expanded = systemOpen,
                    onToggle = { systemOpen = !systemOpen },
                    headerTag = "drawer_system",
                    leadingIcon = Icons.Rounded.Tune,
                    iconTint = BeeByteColors.Azure,
                    containerColor = Color(0xFF0B0D11)
                ) {
                    SystemIconToggleRow("Wi-Fi", SystemAlertType.WIFI, Color(0xFF38BDF8), t.wifiAlertsEnabled, tag = "event_wifi_switch") {
                        onEventTogglesChange(t.copy(wifiAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Mobile data", SystemAlertType.MOBILE_DATA, BeeByteColors.Mint, t.mobileDataAlertsEnabled, tag = "event_mobile_data_switch") {
                        onEventTogglesChange(t.copy(mobileDataAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Bluetooth", SystemAlertType.BLUETOOTH, Color(0xFF60A5FA), t.bluetoothAlertsEnabled) {
                        onEventTogglesChange(t.copy(bluetoothAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Hotspot", SystemAlertType.HOTSPOT, Color(0xFFFB923C), t.hotspotAlertsEnabled) {
                        onEventTogglesChange(t.copy(hotspotAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Airplane mode", SystemAlertType.AIRPLANE_MODE, BeeByteColors.Honey, t.airplaneAlertsEnabled) {
                        onEventTogglesChange(t.copy(airplaneAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("VPN", SystemAlertType.VPN, Color(0xFFA78BFA), t.vpnAlertsEnabled) {
                        onEventTogglesChange(t.copy(vpnAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Headphones", SystemAlertType.HEADPHONES, BeeByteColors.Mint, t.headphoneAlertsEnabled) {
                        onEventTogglesChange(t.copy(headphoneAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Sound mode", SystemAlertType.RINGER_MODE, BeeByteColors.Honey, t.ringerModeAlertsEnabled, stateHint = "Vibrate", tag = "event_ringer_switch") {
                        onEventTogglesChange(t.copy(ringerModeAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Do Not Disturb", SystemAlertType.DO_NOT_DISTURB, Color(0xFFC084FC), t.dndAlertsEnabled) {
                        onEventTogglesChange(t.copy(dndAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Auto brightness", SystemAlertType.ADAPTIVE_BRIGHTNESS, BeeByteColors.Honey, t.adaptiveBrightnessAlertsEnabled) {
                        onEventTogglesChange(t.copy(adaptiveBrightnessAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Dark theme", SystemAlertType.DARK_MODE, Color(0xFFE2E8F0), t.darkModeAlertsEnabled) {
                        onEventTogglesChange(t.copy(darkModeAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("Auto-rotate", SystemAlertType.AUTO_ROTATE, BeeByteColors.Azure, t.autoRotateAlertsEnabled) {
                        onEventTogglesChange(t.copy(autoRotateAlertsEnabled = it))
                    }
                    HorizontalDivider(color = Color(0xFF1C2029))
                    SystemIconToggleRow("USB device", SystemAlertType.USB_DEVICE, Color(0xFF34D399), t.usbAlertsEnabled, tag = "event_usb_switch") {
                        onEventTogglesChange(t.copy(usbAlertsEnabled = it))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(92.dp))
    }

    if (showNotifAppFilterDialog) {
        AppFilterDialog(
            title = "Message apps",
            installedApps = installedApps,
            selectedPackages = state.eventToggles.filteredNotificationPackages,
            allowlistMode = state.eventToggles.notificationAllowlistMode,
            onAllowlistModeChange = onNotificationAllowlistModeChange,
            onTogglePackage = onToggleFilteredNotificationPackage,
            onDismiss = { showNotifAppFilterDialog = false }
        )
    }
}

@Composable
internal fun BeeByteWordmark(modifier: Modifier = Modifier) {
    Text(
        text = "BeeByte",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        letterSpacing = (-0.8).sp,
        fontSize = 31.sp,
        lineHeight = 35.sp,
        modifier = modifier
    )
}

@Composable
internal fun AppFilterDialog(
    title: String,
    installedApps: List<CachedShortcutApp>,
    selectedPackages: Set<String>,
    allowlistMode: Boolean?,
    onAllowlistModeChange: ((Boolean) -> Unit)?,
    onTogglePackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF111318),
        titleContentColor = Color.White,
        title = { Text(text = title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (allowlistMode != null && onAllowlistModeChange != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val blockSelected = !allowlistMode
                        val allowSelected = allowlistMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (blockSelected) BeeByteColors.Honey else Color(0xFF1B1E26))
                                .clickable { onAllowlistModeChange(false) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Block selected",
                                color = if (blockSelected) BeeByteColors.HoneyDarkText else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (allowSelected) BeeByteColors.Honey else Color(0xFF1B1E26))
                                .clickable { onAllowlistModeChange(true) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Only selected",
                                color = if (allowSelected) BeeByteColors.HoneyDarkText else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (installedApps.isEmpty()) {
                    Text(
                        text = "No apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BeeByteColors.DarkOnSurfaceMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(installedApps, key = { it.packageName }) { app ->
                            val selected = app.packageName in selectedPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color(0xFF1D222D) else Color.Transparent)
                                    .clickable { onTogglePackage(app.packageName) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val iconBitmap = app.icon
                                if (iconBitmap != null) {
                                    Image(
                                        bitmap = iconBitmap,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF252A36)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = app.label.take(1).uppercase(),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = app.label,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (selected) "Selected" else "",
                                    color = BeeByteColors.Honey,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Done", color = BeeByteColors.Honey)
            }
        }
    )
}

@Composable
internal fun CollapsibleDrawerCard(
    title: String,
    summaryText: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTag: String? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    actionContentDescription: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
    usePencilIcon: Boolean = false,
    leadingIcon: ImageVector? = null,
    iconTint: Color = BeeByteColors.Honey,
    containerColor: Color = Color(0xFF111318),
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "drawerChevron"
    )
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, Color(0xFF20242E))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .then(if (headerTag != null) Modifier.testTag(headerTag) else Modifier),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (leadingIcon != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(iconTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (expanded && actionIcon != null && onAction != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1D26))
                                .clickable(enabled = actionEnabled, role = Role.Button, onClick = onAction),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = actionIcon,
                                contentDescription = actionContentDescription ?: actionLabel,
                                tint = if (actionEnabled) BeeByteColors.Honey else BeeByteColors.DarkOnSurfaceMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else if (expanded && actionLabel != null && onAction != null) {
                        Text(
                            text = actionLabel,
                            color = if (actionEnabled) BeeByteColors.Honey else BeeByteColors.DarkOnSurfaceMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = actionEnabled, role = Role.Button, onClick = onAction)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    } else if (summaryText.isNotBlank()) {
                        Text(
                            text = summaryText,
                            color = BeeByteColors.DarkOnSurfaceMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (usePencilIcon) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (expanded) BeeByteColors.Honey.copy(alpha = 0.16f)
                                    else Color(0xFF1A1D26)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit $title",
                                tint = if (expanded) BeeByteColors.Honey else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(240)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(220)) + fadeOut(tween(140))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = Color(0xFF1F232C))
                    content()
                }
            }
        }
    }
}

@Composable
internal fun WavySettingRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    activeColor: Color,
    onValueChange: (Float) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    sliderTag: String,
    enabled: Boolean = true
) {
    var stepPulseToken by remember { mutableIntStateOf(0) }
    var stepWaveActive by remember { mutableStateOf(false) }
    LaunchedEffect(stepPulseToken) {
        if (stepPulseToken > 0) {
            stepWaveActive = true
            delay(380L)
            stepWaveActive = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) Color.White else BeeByteColors.DarkOnSurfaceMuted,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallStepCircle("−", enabled = enabled) {
                    stepPulseToken++
                    onDecrement()
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E222B))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = valueText,
                        color = if (enabled) Color.White else BeeByteColors.DarkOnSurfaceMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                SmallStepCircle("+", enabled = enabled) {
                    stepPulseToken++
                    onIncrement()
                }
            }
        }

        WavySlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            step = step,
            enabled = enabled,
            animateWave = stepWaveActive,
            wavyOnDrag = true,
            activeColor = activeColor,
            inactiveColor = Color(0xFF2E323D),
            height = 30.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag)
        )
    }
}

@Composable
private fun VectorEventToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    vector: ImageVector,
    leadingIndent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    IconEventToggleRow(
        title = title,
        checked = checked,
        accent = accent,
        icon = { c -> Icon(imageVector = vector, contentDescription = title, tint = c, modifier = Modifier.size(16.dp)) },
        leadingIndent = leadingIndent,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun SystemIconToggleRow(
    title: String,
    type: SystemAlertType,
    accent: Color,
    checked: Boolean,
    stateHint: String = "",
    tag: String? = null,
    leadingIndent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    IconEventToggleRow(
        title = title,
        checked = checked,
        accent = accent,
        icon = { c -> SystemEventIcon(type = type, color = c, size = 16.dp, isPositive = true, stateHint = stateHint) },
        tag = tag,
        leadingIndent = leadingIndent,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun IconEventToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    icon: @Composable (Color) -> Unit,
    tag: String? = null,
    leadingIndent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (leadingIndent) 14.dp else 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (leadingIndent) 8.dp else 12.dp)
        ) {
            if (leadingIndent) {
                // Keep nested row icon badges aligned vertically with the ranked priority rows above.
                Box(modifier = Modifier.width(18.dp))
            }
            SourceBadgeIcon(color = if (checked) accent else BeeByteColors.DarkOnSurfaceMuted) {
                icon(if (checked) accent else BeeByteColors.DarkOnSurfaceMuted)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = Color.White
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
private fun SourceBadgeIcon(color: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun SmallStepCircle(symbol: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(0xFF1B1E26))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (enabled) Color.White.copy(alpha = 0.85f) else BeeByteColors.DarkOnSurfaceMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun countEnabledActivities(t: EventTogglesConfig): Int =
    listOf(
        t.callsEnabled,
        t.notificationsEnabled,
        t.mediaEnabled,
        t.navigationEnabled,
        t.progressEnabled,
        t.timerEnabled,
        t.screenRecordingEnabled,
        t.chargingEnabled,
        t.lowBatteryEnabled,
        t.flashlightEnabled
    ).count { it }

private fun countEnabledSystem(t: EventTogglesConfig): Int =
    listOf(
        t.wifiAlertsEnabled,
        t.mobileDataAlertsEnabled,
        t.bluetoothAlertsEnabled,
        t.hotspotAlertsEnabled,
        t.airplaneAlertsEnabled,
        t.vpnAlertsEnabled,
        t.headphoneAlertsEnabled,
        t.ringerModeAlertsEnabled,
        t.dndAlertsEnabled,
        t.adaptiveBrightnessAlertsEnabled,
        t.darkModeAlertsEnabled,
        t.autoRotateAlertsEnabled,
        t.usbAlertsEnabled
    ).count { it }

@Composable
private fun PriorityVectorToggleRow(
    rank: Int,
    total: Int,
    title: String,
    checked: Boolean,
    accent: Color,
    vector: ImageVector,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    PriorityCustomToggleRow(
        rank = rank,
        total = total,
        title = title,
        checked = checked,
        accent = accent,
        icon = { c ->
            Icon(
                imageVector = vector,
                contentDescription = title,
                tint = c,
                modifier = Modifier.size(16.dp)
            )
        },
        onMoveUp = onMoveUp,
        onMoveDown = onMoveDown,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun PriorityCustomToggleRow(
    rank: Int,
    total: Int,
    title: String,
    checked: Boolean,
    accent: Color,
    icon: @Composable (Color) -> Unit,
    extraChipIcon: ImageVector? = null,
    extraChipCount: Int? = null,
    onExtraChipClick: (() -> Unit)? = null,
    extraChipContentDescription: String? = null,
    extraChipTag: String? = null,
    extraChipActive: Boolean = false,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.width(18.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "$rank",
                    color = if (rank == 1) BeeByteColors.Honey else BeeByteColors.DarkOnSurfaceMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            SourceBadgeIcon(color = if (checked) accent else BeeByteColors.DarkOnSurfaceMuted) {
                icon(if (checked) accent else BeeByteColors.DarkOnSurfaceMuted)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (extraChipIcon != null && onExtraChipClick != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (extraChipActive) BeeByteColors.Honey else Color(0xFF1D212B))
                        .clickable(role = Role.Button, onClick = onExtraChipClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .then(if (extraChipTag != null) Modifier.testTag(extraChipTag) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = extraChipIcon,
                        contentDescription = extraChipContentDescription,
                        tint = if (extraChipActive) BeeByteColors.HoneyDarkText else BeeByteColors.Azure,
                        modifier = Modifier.size(14.dp)
                    )
                    if (extraChipCount != null && extraChipCount > 0) {
                        Text(
                            text = "$extraChipCount",
                            fontSize = 10.5.sp,
                            color = if (extraChipActive) BeeByteColors.HoneyDarkText else BeeByteColors.Azure,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1D26))
                    .clickable(enabled = rank > 1, role = Role.Button, onClick = onMoveUp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Higher priority",
                    tint = if (rank > 1) Color.White else BeeByteColors.DarkOnSurfaceMuted.copy(alpha = 0.3f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1D26))
                    .clickable(enabled = rank < total, role = Role.Button, onClick = onMoveDown),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Lower priority",
                    tint = if (rank < total) Color.White else BeeByteColors.DarkOnSurfaceMuted.copy(alpha = 0.3f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

private fun buildPreviewState(
    category: PreviewCategory,
    expanded: Boolean,
    baseState: HomeUiState
): IslandUiState {
    val activity = when (category) {
        PreviewCategory.DEFAULT -> null
        PreviewCategory.MEDIA -> LiveActivity(
            id = ActivityId("preview:media"),
            source = ActivitySource.MEDIA,
            priority = ActivityPriority.NORMAL,
            title = "All These Things That I've Done",
            subtitle = "The Killers",
            media = MediaActivityPayload(
                title = "All These Things That I've Done",
                artist = "The Killers",
                isPlaying = true,
                durationMs = 301_000L,
                positionMs = 162_000L,
                playbackSpeed = 0f,
                lastPositionUpdateElapsedMs = 0L,
                audioOutputLabel = "Pixel Buds Pro"
            ),
            updatedAtEpochMs = 1L
        )
        PreviewCategory.MAPS -> LiveActivity(
            id = ActivityId("preview:maps"),
            source = ActivitySource.NAVIGATION,
            priority = ActivityPriority.HIGH,
            title = "Connaught Place",
            subtitle = "14 min • 4.2 km",
            navigation = NavigationActivityPayload(
                instruction = "Head north",
                distanceText = "250 m",
                etaText = "14 min • 4.2 km",
                destinationText = "Connaught Place",
                maneuver = NavigationManeuver.RIGHT,
                appName = "Google Maps",
                progressFraction = 0.62f
            ),
            updatedAtEpochMs = 1L
        )
        PreviewCategory.CHARGING -> LiveActivity(
            id = ActivityId("preview:charging"),
            source = ActivitySource.CHARGING,
            priority = ActivityPriority.HIGH,
            title = "Charging",
            subtitle = "78%",
            charging = ChargingActivityPayload(
                batteryPercent = 78,
                isCharging = true,
                sourceLabel = "Charging",
                voltageVolts = 4.2f,
                watts = 18.4f,
                temperatureCelsius = 34.0f
            ),
            updatedAtEpochMs = 1L
        )
    }

    val mode = when {
        expanded -> IslandPresentationMode.EXPANDED
        activity != null -> IslandPresentationMode.COMPACT
        else -> IslandPresentationMode.IDLE
    }

    return IslandUiState(
        serviceStatus = OverlayServiceStatus.RUNNING,
        presentationMode = mode,
        primaryActivity = activity,
        activeActivities = listOfNotNull(activity),
        offset = baseState.positionOffset,
        landscapeOffset = baseState.landscapeOffset,
        expandedOffset = baseState.expandedOffset,
        appearanceConfig = baseState.appearanceConfig,
        cameraCutout = baseState.cameraCutout,
        gestures = baseState.gestures,
        eventToggles = baseState.eventToggles,
        petShortcuts = baseState.petShortcuts,
        batteryPercent = 78
    )
}
