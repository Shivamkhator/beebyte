package com.BeeByte.app.ui

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.designsystem.BeeByteSpacing
import com.BeeByte.app.core.model.CameraCutoutConfig
import com.BeeByte.app.core.model.GestureConfig
import com.BeeByte.app.core.model.IslandAppearanceConfig
import com.BeeByte.app.core.model.IslandGestureAction
import com.BeeByte.app.core.overlay.CachedShortcutApp
import kotlin.math.roundToInt

private enum class AppPickerTarget {
    SHORTCUTS,
    GESTURE_SINGLE,
    GESTURE_DOUBLE,
    GESTURE_LONG
}

@Composable
fun AppearanceScreen(
    state: HomeUiState,
    installedApps: List<CachedShortcutApp>,
    onHorizontalOffsetChange: (Float) -> Unit,
    onVerticalOffsetChange: (Float) -> Unit,
    onResetPosition: () -> Unit,
    onWidthPercentChange: (Int) -> Unit,
    onCompactHeightChange: (Int) -> Unit,
    onExpandedWidthDpChange: (Int) -> Unit,
    onExpandedHeightDpChange: (Int) -> Unit,
    onAutoCollapseChange: (Int) -> Unit,
    onLockToCameraOrientationChange: (Boolean) -> Unit,
    onCameraEnabledChange: (Boolean) -> Unit,
    onCameraDiameterChange: (Int) -> Unit,
    onCameraOffsetXChange: (Float) -> Unit,
    onCameraOffsetYChange: (Float) -> Unit,
    onResetCamera: () -> Unit,
    onGestureConfigChange: (GestureConfig) -> Unit,
    onTogglePetShortcut: (String) -> Unit,
    onClearPetShortcuts: () -> Unit,
    onResetAppearance: () -> Unit,
    modifier: Modifier = Modifier,
    onLandscapeHorizontalOffsetChange: (Float) -> Unit = {},
    onLandscapeVerticalOffsetChange: (Float) -> Unit = {},
    onExpandedHorizontalOffsetChange: (Float) -> Unit = {},
    onExpandedVerticalOffsetChange: (Float) -> Unit = {},
    onHideInFullscreenChange: (Boolean) -> Unit = {},
    onHideOnLockScreenChange: (Boolean) -> Unit = {},
    onAppearanceLockedChange: (Boolean) -> Unit = {},
    onToggleHiddenOverlayPackage: (String) -> Unit = {},
    onAutoDetectCamera: () -> Unit = {}
) {
    var pickerTarget by remember { mutableStateOf<AppPickerTarget?>(null) }
    var gestureEditSlot by remember { mutableStateOf<AppPickerTarget?>(null) }
    var showHiddenAppsDialog by remember { mutableStateOf(false) }

    // All drawers start collapsed by default.
    var cameraCutoutOpen by rememberSaveable { mutableStateOf(false) }
    var shortcutsOpen by rememberSaveable { mutableStateOf(false) }
    var positionOpen by rememberSaveable { mutableStateOf(false) }
    var editingExpandedPos by rememberSaveable { mutableStateOf(false) }
    var editingLandscapePos by rememberSaveable { mutableStateOf(false) }
    var sizeOpen by rememberSaveable { mutableStateOf(false) }
    var gesturesOpen by rememberSaveable { mutableStateOf(false) }
    var visibilityOpen by rememberSaveable { mutableStateOf(false) }

    val cfg = state.appearanceConfig
    val locked = cfg.isAppearanceLocked
    val density = LocalDensity.current.density
    val activeOffset = if (editingLandscapePos) state.landscapeOffset else state.positionOffset

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BeeByteSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: Creative BeeByte wordmark + symbol-only Lock & Reset controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeeByteWordmark(modifier = Modifier.testTag("appearance_title_text"))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (locked) BeeByteColors.Honey else Color(0xFF14171F))
                        .border(
                            1.dp,
                            if (locked) BeeByteColors.Honey else Color(0xFF252A36),
                            CircleShape
                        )
                        .clickable(role = Role.Button) { onAppearanceLockedChange(!locked) }
                        .testTag("lock_appearance_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = if (locked) "Unlock appearance" else "Lock appearance",
                        tint = if (locked) BeeByteColors.HoneyDarkText else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF14171F))
                        .border(1.dp, Color(0xFF252A36), CircleShape)
                        .clickable(enabled = !locked, role = Role.Button, onClick = onResetAppearance)
                        .testTag("reset_appearance_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset all appearance settings",
                        tint = if (!locked) BeeByteColors.Honey else BeeByteColors.DarkOnSurfaceMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // 1. Camera Cutout at the top
        CollapsibleDrawerCard(
            title = "Camera Cutout",
            summaryText = if (state.cameraCutout.enabled) "${state.cameraCutout.diameterDp} dp" else "Off",
            expanded = cameraCutoutOpen,
            onToggle = { cameraCutoutOpen = !cameraCutoutOpen },
            headerTag = "drawer_camera_cutout",
            actionIcon = Icons.Rounded.RestartAlt,
            actionContentDescription = "Reset camera cutout",
            actionEnabled = !locked,
            onAction = onResetCamera,
            usePencilIcon = true,
            leadingIcon = Icons.Rounded.CameraAlt,
            iconTint = BeeByteColors.Honey
        ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avoid front camera",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.cameraCutout.enabled,
                        enabled = !locked,
                        onCheckedChange = onCameraEnabledChange
                    )
                }

                HorizontalDivider(color = Color(0xFF1F232C))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Find camera automatically",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BeeByteColors.DarkOnSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1D222D))
                            .clickable(enabled = !locked, role = Role.Button, onClick = onAutoDetectCamera),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Detect camera automatically",
                            tint = if (!locked) BeeByteColors.Honey else BeeByteColors.DarkOnSurfaceMuted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1F232C))
                WavySettingRow(
                    label = "Camera size",
                    valueText = "${state.cameraCutout.diameterDp} dp",
                    value = state.cameraCutout.diameterDp.toFloat(),
                    valueRange = CameraCutoutConfig.MIN_DIAMETER_DP.toFloat()..CameraCutoutConfig.MAX_DIAMETER_DP.toFloat(),
                    step = 1f,
                    activeColor = Color.White,
                    enabled = !locked && state.cameraCutout.enabled,
                    onValueChange = { onCameraDiameterChange(it.roundToInt()) },
                    onDecrement = { onCameraDiameterChange((state.cameraCutout.diameterDp - 1).coerceAtLeast(CameraCutoutConfig.MIN_DIAMETER_DP)) },
                    onIncrement = { onCameraDiameterChange((state.cameraCutout.diameterDp + 1).coerceAtMost(CameraCutoutConfig.MAX_DIAMETER_DP)) },
                    sliderTag = "camera_diameter_slider"
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                WavySettingRow(
                    label = "Left / right",
                    valueText = formatOffsetDp(state.cameraCutout.offsetXDp),
                    value = state.cameraCutout.offsetXDp,
                    valueRange = CameraCutoutConfig.MIN_OFFSET_X_DP..CameraCutoutConfig.MAX_OFFSET_X_DP,
                    step = 1f,
                    activeColor = BeeByteColors.Honey,
                    enabled = !locked && state.cameraCutout.enabled,
                    onValueChange = onCameraOffsetXChange,
                    onDecrement = { onCameraOffsetXChange((state.cameraCutout.offsetXDp - 1f).coerceAtLeast(CameraCutoutConfig.MIN_OFFSET_X_DP)) },
                    onIncrement = { onCameraOffsetXChange((state.cameraCutout.offsetXDp + 1f).coerceAtMost(CameraCutoutConfig.MAX_OFFSET_X_DP)) },
                    sliderTag = "camera_offset_x_slider"
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                WavySettingRow(
                    label = "Top / bottom",
                    valueText = formatOffsetDp(state.cameraCutout.offsetYDp),
                    value = state.cameraCutout.offsetYDp,
                    valueRange = CameraCutoutConfig.MIN_OFFSET_Y_DP..CameraCutoutConfig.MAX_OFFSET_Y_DP,
                    step = 1f,
                    activeColor = BeeByteColors.Azure,
                    enabled = !locked && state.cameraCutout.enabled,
                    onValueChange = onCameraOffsetYChange,
                    onDecrement = { onCameraOffsetYChange((state.cameraCutout.offsetYDp - 1f).coerceAtLeast(CameraCutoutConfig.MIN_OFFSET_Y_DP)) },
                    onIncrement = { onCameraOffsetYChange((state.cameraCutout.offsetYDp + 1f).coerceAtMost(CameraCutoutConfig.MAX_OFFSET_Y_DP)) },
                    sliderTag = "camera_offset_y_slider"
                )
            }

            // 2. App Shortcuts near the top
            CollapsibleDrawerCard(
                title = "App Shortcuts",
                summaryText = if (state.petShortcuts.isEmpty()) "None" else "${state.petShortcuts.size}/4",
                expanded = shortcutsOpen,
                onToggle = { shortcutsOpen = !shortcutsOpen },
                headerTag = "drawer_app_shortcuts",
                actionIcon = if (state.petShortcuts.isNotEmpty()) Icons.Rounded.DeleteOutline else null,
                actionContentDescription = "Clear shortcuts",
                actionEnabled = !locked,
                onAction = onClearPetShortcuts,
                usePencilIcon = true,
                leadingIcon = Icons.Rounded.Apps,
                iconTint = BeeByteColors.Azure
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val selectedApps = remember(state.petShortcuts, installedApps) {
                        state.petShortcuts.mapNotNull { pkg -> installedApps.firstOrNull { it.packageName == pkg } }
                    }
                    if (selectedApps.isEmpty()) {
                        Text(
                            text = "None picked",
                            style = MaterialTheme.typography.bodySmall,
                            color = BeeByteColors.DarkOnSurfaceMuted
                        )
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            selectedApps.forEach { app ->
                                val iconBitmap = app.icon
                                if (iconBitmap != null) {
                                    Image(
                                        bitmap = iconBitmap,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1D222D))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1D222D)),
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
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E222D))
                            .clickable(enabled = !locked, role = Role.Button) { pickerTarget = AppPickerTarget.SHORTCUTS },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add app shortcuts",
                            tint = if (!locked) BeeByteColors.Honey else BeeByteColors.DarkOnSurfaceMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 3. Position (Centered symbol selectors + negative dp support)
            val expandedPos = state.expandedOffset
            CollapsibleDrawerCard(
                title = "Position",
                summaryText = if (editingExpandedPos) {
                    "${formatOffsetDp(expandedPos.xDp)}, ${formatOffsetDp(expandedPos.yDp)}"
                } else {
                    "${formatOffsetDp(activeOffset.xDp)}, ${formatOffsetDp(activeOffset.yDp)}"
                },
                expanded = positionOpen,
                onToggle = { positionOpen = !positionOpen },
                headerTag = "drawer_position",
                actionIcon = Icons.Rounded.RestartAlt,
                actionContentDescription = "Reset position",
                actionEnabled = !locked,
                onAction = onResetPosition,
                usePencilIcon = true,
                leadingIcon = Icons.Rounded.OpenWith,
                iconTint = BeeByteColors.Mint
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(Color(0xFF171A21))
                            .border(1.dp, Color(0xFF252A36), RoundedCornerShape(percent = 50))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CenteredSymbolPill(
                            icon = Icons.Rounded.CloseFullscreen,
                            contentDescription = "Collapsed position",
                            selected = !editingExpandedPos,
                            tag = "pos_mode_collapsed"
                        ) { editingExpandedPos = false }
                        CenteredSymbolPill(
                            icon = Icons.Rounded.OpenInFull,
                            contentDescription = "Expanded position",
                            selected = editingExpandedPos,
                            tag = "pos_mode_expanded"
                        ) { editingExpandedPos = true }
                    }
                }
                if (!editingExpandedPos) {
                    HorizontalDivider(color = Color(0xFF1F232C))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(percent = 50))
                                .background(Color(0xFF171A21))
                                .border(1.dp, Color(0xFF252A36), RoundedCornerShape(percent = 50))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CenteredSymbolPill(
                                icon = Icons.Rounded.StayCurrentPortrait,
                                contentDescription = "Portrait position",
                                selected = !editingLandscapePos,
                                tag = "pos_orient_portrait"
                            ) { editingLandscapePos = false }
                            CenteredSymbolPill(
                                icon = Icons.Rounded.StayCurrentLandscape,
                                contentDescription = "Landscape position",
                                selected = editingLandscapePos,
                                tag = "pos_orient_landscape"
                            ) { editingLandscapePos = true }
                        }
                    }
                    HorizontalDivider(color = Color(0xFF1F232C))
                    WavySettingRow(
                        label = "Left / right",
                        valueText = formatOffsetDp(activeOffset.xDp),
                        value = activeOffset.xDp,
                        valueRange = -120f..120f,
                        step = 1f,
                        activeColor = BeeByteColors.Honey,
                        enabled = !locked,
                        onValueChange = {
                            if (editingLandscapePos) onLandscapeHorizontalOffsetChange(it) else onHorizontalOffsetChange(it)
                        },
                        onDecrement = {
                            val next = (activeOffset.xDp - 1f).coerceAtLeast(-120f)
                            if (editingLandscapePos) onLandscapeHorizontalOffsetChange(next) else onHorizontalOffsetChange(next)
                        },
                        onIncrement = {
                            val next = (activeOffset.xDp + 1f).coerceAtMost(120f)
                            if (editingLandscapePos) onLandscapeHorizontalOffsetChange(next) else onHorizontalOffsetChange(next)
                        },
                        sliderTag = "horizontal_position_slider"
                    )
                    HorizontalDivider(color = Color(0xFF1F232C))
                    WavySettingRow(
                        label = "Top / bottom",
                        valueText = formatOffsetDp(activeOffset.yDp),
                        value = activeOffset.yDp.coerceIn(-40f, 80f),
                        valueRange = -40f..80f,
                        step = 1f,
                        activeColor = BeeByteColors.Azure,
                        enabled = !locked,
                        onValueChange = {
                            if (editingLandscapePos) onLandscapeVerticalOffsetChange(it) else onVerticalOffsetChange(it)
                        },
                        onDecrement = {
                            val next = (activeOffset.yDp - 1f).coerceAtLeast(-40f)
                            if (editingLandscapePos) onLandscapeVerticalOffsetChange(next) else onVerticalOffsetChange(next)
                        },
                        onIncrement = {
                            val next = (activeOffset.yDp + 1f).coerceAtMost(80f)
                            if (editingLandscapePos) onLandscapeVerticalOffsetChange(next) else onVerticalOffsetChange(next)
                        },
                        sliderTag = "vertical_position_slider"
                    )
                    HorizontalDivider(color = Color(0xFF1F232C))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Follow camera on rotation",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = cfg.lockToCameraOrientation,
                            enabled = !locked,
                            onCheckedChange = onLockToCameraOrientationChange
                        )
                    }
                } else {
                    HorizontalDivider(color = Color(0xFF1F232C))
                    WavySettingRow(
                        label = "Left / right",
                        valueText = formatOffsetDp(expandedPos.xDp),
                        value = expandedPos.xDp,
                        valueRange = -120f..120f,
                        step = 1f,
                        activeColor = BeeByteColors.Honey,
                        enabled = !locked,
                        onValueChange = onExpandedHorizontalOffsetChange,
                        onDecrement = { onExpandedHorizontalOffsetChange((expandedPos.xDp - 1f).coerceAtLeast(-120f)) },
                        onIncrement = { onExpandedHorizontalOffsetChange((expandedPos.xDp + 1f).coerceAtMost(120f)) },
                        sliderTag = "expanded_horizontal_position_slider"
                    )
                    HorizontalDivider(color = Color(0xFF1F232C))
                    WavySettingRow(
                        label = "Below pill gap",
                        valueText = formatOffsetDp(expandedPos.yDp),
                        value = expandedPos.yDp.coerceIn(-40f, 120f),
                        valueRange = -40f..120f,
                        step = 1f,
                        activeColor = BeeByteColors.Azure,
                        enabled = !locked,
                        onValueChange = onExpandedVerticalOffsetChange,
                        onDecrement = { onExpandedVerticalOffsetChange((expandedPos.yDp - 1f).coerceAtLeast(-40f)) },
                        onIncrement = { onExpandedVerticalOffsetChange((expandedPos.yDp + 1f).coerceAtMost(120f)) },
                        sliderTag = "expanded_vertical_position_slider"
                    )
                }
            }

            // 4. Size (Compact pill dimensions; Expanded auto-captures 1024px display width & fits content height)
            CollapsibleDrawerCard(
                title = "Size",
                summaryText = "${cfg.widthPercent}% • ${cfg.compactHeightDp} dp",
                expanded = sizeOpen,
                onToggle = { sizeOpen = !sizeOpen },
                headerTag = "drawer_size",
                usePencilIcon = true,
                leadingIcon = Icons.Rounded.AspectRatio,
                iconTint = BeeByteColors.Honey
            ) {
                WavySettingRow(
                    label = "Width",
                    valueText = "${cfg.widthPercent}%",
                    value = cfg.widthPercent.toFloat(),
                    valueRange = IslandAppearanceConfig.MIN_WIDTH_PERCENT.toFloat()..IslandAppearanceConfig.MAX_WIDTH_PERCENT.toFloat(),
                    step = 5f,
                    activeColor = BeeByteColors.Honey,
                    enabled = !locked,
                    onValueChange = { onWidthPercentChange(it.roundToInt()) },
                    onDecrement = { onWidthPercentChange((cfg.widthPercent - 5).coerceAtLeast(IslandAppearanceConfig.MIN_WIDTH_PERCENT)) },
                    onIncrement = { onWidthPercentChange((cfg.widthPercent + 5).coerceAtMost(IslandAppearanceConfig.MAX_WIDTH_PERCENT)) },
                    sliderTag = "capsule_width_slider"
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                WavySettingRow(
                    label = "Height",
                    valueText = "${cfg.compactHeightDp} dp",
                    value = cfg.compactHeightDp.toFloat(),
                    valueRange = IslandAppearanceConfig.MIN_COMPACT_HEIGHT_DP.toFloat()..IslandAppearanceConfig.MAX_COMPACT_HEIGHT_DP.toFloat(),
                    step = 1f,
                    activeColor = BeeByteColors.Mint,
                    enabled = !locked,
                    onValueChange = { onCompactHeightChange(it.roundToInt()) },
                    onDecrement = { onCompactHeightChange((cfg.compactHeightDp - 1).coerceAtLeast(IslandAppearanceConfig.MIN_COMPACT_HEIGHT_DP)) },
                    onIncrement = { onCompactHeightChange((cfg.compactHeightDp + 1).coerceAtMost(IslandAppearanceConfig.MAX_COMPACT_HEIGHT_DP)) },
                    sliderTag = "compact_height_slider"
                )
            }

            // 5. Gestures
            CollapsibleDrawerCard(
                title = "Gestures",
                summaryText = formatGestureAction(state.gestures.singleTap),
                expanded = gesturesOpen,
                onToggle = { gesturesOpen = !gesturesOpen },
                headerTag = "drawer_gestures",
                usePencilIcon = true,
                leadingIcon = Icons.Rounded.TouchApp,
                iconTint = BeeByteColors.Mint
            ) {
                GestureRow(
                    title = "Tap",
                    valueText = formatGestureLabel(state.gestures.singleTap, state.gestures.singleTapAppPackage, installedApps),
                    enabled = !locked,
                    onClick = { gestureEditSlot = AppPickerTarget.GESTURE_SINGLE }
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                GestureRow(
                    title = "Double tap",
                    valueText = formatGestureLabel(state.gestures.doubleTap, state.gestures.doubleTapAppPackage, installedApps),
                    enabled = !locked,
                    onClick = { gestureEditSlot = AppPickerTarget.GESTURE_DOUBLE }
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                GestureRow(
                    title = "Long press",
                    valueText = formatGestureLabel(state.gestures.longPress, state.gestures.longPressAppPackage, installedApps),
                    enabled = !locked,
                    onClick = { gestureEditSlot = AppPickerTarget.GESTURE_LONG }
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Haptics",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.gestures.hapticFeedbackEnabled,
                        enabled = !locked,
                        onCheckedChange = { onGestureConfigChange(state.gestures.copy(hapticFeedbackEnabled = it)) }
                    )
                }
            }

            // 6. Visibility (including Auto-close after)
            CollapsibleDrawerCard(
                title = "Visibility",
                summaryText = buildString {
                    val hiddenCount = state.eventToggles.hiddenOverlayPackages.size
                    val custom = cfg.hideOnLockScreen || cfg.hideInFullscreen ||
                        hiddenCount > 0 || cfg.autoCollapseSeconds > 0
                    append(if (custom) "Custom" else "Always on")
                },
                expanded = visibilityOpen,
                onToggle = { visibilityOpen = !visibilityOpen },
                headerTag = "drawer_visibility_rules",
                usePencilIcon = true,
                leadingIcon = Icons.Rounded.VisibilityOff,
                iconTint = BeeByteColors.Coral
            ) {
                WavySettingRow(
                    label = "Auto-close after",
                    valueText = if (cfg.autoCollapseSeconds == 0) "Off" else "${cfg.autoCollapseSeconds}s",
                    value = cfg.autoCollapseSeconds.toFloat(),
                    valueRange = 0f..IslandAppearanceConfig.MAX_AUTO_COLLAPSE_SECONDS.toFloat(),
                    step = 1f,
                    activeColor = BeeByteColors.Honey,
                    enabled = !locked,
                    onValueChange = { onAutoCollapseChange(it.roundToInt()) },
                    onDecrement = { onAutoCollapseChange((cfg.autoCollapseSeconds - 1).coerceAtLeast(0)) },
                    onIncrement = { onAutoCollapseChange((cfg.autoCollapseSeconds + 1).coerceAtMost(IslandAppearanceConfig.MAX_AUTO_COLLAPSE_SECONDS)) },
                    sliderTag = "auto_collapse_slider"
                )
                HorizontalDivider(color = Color(0xFF1F232C))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hide in fullscreen",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = cfg.hideInFullscreen,
                        enabled = !locked,
                        onCheckedChange = onHideInFullscreenChange
                    )
                }
                HorizontalDivider(color = Color(0xFF1F232C))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hide on lock screen",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = cfg.hideOnLockScreen,
                        enabled = !locked,
                        onCheckedChange = onHideOnLockScreenChange
                    )
                }
                HorizontalDivider(color = Color(0xFF1F232C))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !locked, role = Role.Button) { showHiddenAppsDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide in selected apps",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                        val hiddenCount = state.eventToggles.hiddenOverlayPackages.size
                        Text(
                            text = if (hiddenCount == 0) "None" else "$hiddenCount selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = BeeByteColors.DarkOnSurfaceMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = BeeByteColors.DarkOnSurfaceMuted
                    )
                }
            }

        Spacer(modifier = Modifier.height(92.dp))
    }

    if (gestureEditSlot != null) {
        val slot = gestureEditSlot!!
        val currentAction = when (slot) {
            AppPickerTarget.GESTURE_SINGLE -> state.gestures.singleTap
            AppPickerTarget.GESTURE_DOUBLE -> state.gestures.doubleTap
            AppPickerTarget.GESTURE_LONG -> state.gestures.longPress
            AppPickerTarget.SHORTCUTS -> IslandGestureAction.NONE
        }
        AlertDialog(
            onDismissRequest = { gestureEditSlot = null },
            containerColor = Color(0xFF111318),
            titleContentColor = Color.White,
            title = {
                Text(
                    text = when (slot) {
                        AppPickerTarget.GESTURE_SINGLE -> "Tap"
                        AppPickerTarget.GESTURE_DOUBLE -> "Double tap"
                        AppPickerTarget.GESTURE_LONG -> "Long press"
                        AppPickerTarget.SHORTCUTS -> "Shortcuts"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IslandGestureAction.entries.forEach { action ->
                        val selected = action == currentAction
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color(0xFF1E232E) else Color.Transparent)
                                .clickable {
                                    if (action == IslandGestureAction.LAUNCH_APP) {
                                        gestureEditSlot = null
                                        pickerTarget = slot
                                    } else {
                                        val updated = when (slot) {
                                            AppPickerTarget.GESTURE_SINGLE -> state.gestures.copy(singleTap = action)
                                            AppPickerTarget.GESTURE_DOUBLE -> state.gestures.copy(doubleTap = action)
                                            AppPickerTarget.GESTURE_LONG -> state.gestures.copy(longPress = action)
                                            AppPickerTarget.SHORTCUTS -> state.gestures
                                        }
                                        onGestureConfigChange(updated)
                                        gestureEditSlot = null
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatGestureAction(action),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            if (selected) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(BeeByteColors.Honey))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { gestureEditSlot = null }) {
                    Text(text = "Close", color = BeeByteColors.Honey)
                }
            }
        )
    }

    if (pickerTarget != null) {
        val target = pickerTarget!!
        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            containerColor = Color(0xFF111318),
            titleContentColor = Color.White,
            title = {
                Text(
                    text = if (target == AppPickerTarget.SHORTCUTS) {
                        "Pick shortcuts (${state.petShortcuts.size}/${IslandAppearanceConfig.MAX_PET_SHORTCUTS})"
                    } else {
                        "Pick app"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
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
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(installedApps, key = { it.packageName }) { app ->
                            val selected = when (target) {
                                AppPickerTarget.SHORTCUTS -> app.packageName in state.petShortcuts
                                AppPickerTarget.GESTURE_SINGLE -> state.gestures.singleTap == IslandGestureAction.LAUNCH_APP &&
                                    state.gestures.singleTapAppPackage == app.packageName
                                AppPickerTarget.GESTURE_DOUBLE -> state.gestures.doubleTap == IslandGestureAction.LAUNCH_APP &&
                                    state.gestures.doubleTapAppPackage == app.packageName
                                AppPickerTarget.GESTURE_LONG -> state.gestures.longPress == IslandGestureAction.LAUNCH_APP &&
                                    state.gestures.longPressAppPackage == app.packageName
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color(0xFF1D222D) else Color.Transparent)
                                    .clickable {
                                        when (target) {
                                            AppPickerTarget.SHORTCUTS -> onTogglePetShortcut(app.packageName)
                                            AppPickerTarget.GESTURE_SINGLE -> {
                                                onGestureConfigChange(
                                                    state.gestures.copy(
                                                        singleTap = IslandGestureAction.LAUNCH_APP,
                                                        singleTapAppPackage = app.packageName
                                                    )
                                                )
                                                pickerTarget = null
                                            }
                                            AppPickerTarget.GESTURE_DOUBLE -> {
                                                onGestureConfigChange(
                                                    state.gestures.copy(
                                                        doubleTap = IslandGestureAction.LAUNCH_APP,
                                                        doubleTapAppPackage = app.packageName
                                                    )
                                                )
                                                pickerTarget = null
                                            }
                                            AppPickerTarget.GESTURE_LONG -> {
                                                onGestureConfigChange(
                                                    state.gestures.copy(
                                                        longPress = IslandGestureAction.LAUNCH_APP,
                                                        longPressAppPackage = app.packageName
                                                    )
                                                )
                                                pickerTarget = null
                                            }
                                        }
                                    }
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
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(BeeByteColors.Honey)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerTarget = null }) {
                    Text(text = "Done", color = BeeByteColors.Honey)
                }
            }
        )
    }

    if (showHiddenAppsDialog) {
        AppFilterDialog(
            title = "Hide in apps",
            installedApps = installedApps,
            selectedPackages = state.eventToggles.hiddenOverlayPackages,
            allowlistMode = null,
            onAllowlistModeChange = null,
            onTogglePackage = onToggleHiddenOverlayPackage,
            onDismiss = { showHiddenAppsDialog = false }
        )
    }
}

@Composable
private fun CenteredSymbolPill(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) BeeByteColors.Honey else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) BeeByteColors.HoneyDarkText else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun GestureRow(title: String, valueText: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (enabled) Color.White else BeeByteColors.DarkOnSurfaceMuted,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = BeeByteColors.DarkOnSurfaceMuted
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = BeeByteColors.DarkOnSurfaceMuted
            )
        }
    }
}

private fun formatOffsetDp(value: Float): String {
    val rounded = value.roundToInt()
    return when {
        rounded > 0 -> "+${rounded} dp"
        else -> "${rounded} dp"
    }
}

private fun formatGestureAction(action: IslandGestureAction): String = when (action) {
    IslandGestureAction.EXPAND_OR_COLLAPSE -> "Open / Close"
    IslandGestureAction.MEDIA_PLAY_PAUSE -> "Play / Pause / Torch"
    IslandGestureAction.MEDIA_NEXT -> "Next"
    IslandGestureAction.MEDIA_PREVIOUS -> "Previous"
    IslandGestureAction.OPEN_ACTIVE_APP -> "Open app"
    IslandGestureAction.DISMISS_ACTIVITY -> "Dismiss"
    IslandGestureAction.TOGGLE_FLASHLIGHT -> "Flashlight"
    IslandGestureAction.TAKE_SCREENSHOT -> "Screenshot"
    IslandGestureAction.LAUNCH_APP -> "Launch app"
    IslandGestureAction.NONE -> "None"
}

private fun formatGestureLabel(
    action: IslandGestureAction,
    pkg: String?,
    apps: List<CachedShortcutApp>
): String {
    if (action == IslandGestureAction.LAUNCH_APP && !pkg.isNullOrBlank()) {
        val label = apps.firstOrNull { it.packageName == pkg }?.label ?: "App"
        return "Open $label"
    }
    return formatGestureAction(action)
}
