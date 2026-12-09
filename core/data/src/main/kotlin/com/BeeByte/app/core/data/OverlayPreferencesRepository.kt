package com.BeeByte.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.CameraCutoutConfig
import com.BeeByte.app.core.model.ChargingDisplayMode
import com.BeeByte.app.core.model.DEFAULT_ACTIVITY_PRIORITY_ORDER
import com.BeeByte.app.core.model.DualIslandSide
import com.BeeByte.app.core.model.EventTogglesConfig
import com.BeeByte.app.core.model.GestureConfig
import com.BeeByte.app.core.model.IslandAppearanceConfig
import com.BeeByte.app.core.model.IslandGestureAction
import com.BeeByte.app.core.model.IslandPositionOffset
import com.BeeByte.app.core.model.normalizePriorityOrder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.BeeByteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "BeeByte_preferences"
)

/**
 * Local-only DataStore repository for BeeByte Live Activities state, offsets, camera zone,
 * gesture shortcuts, event toggles, and app shortcuts.
 */
@Singleton
class OverlayPreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private object Keys {
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OFFSET_X_DP = floatPreferencesKey("offset_x_dp")
        val OFFSET_Y_DP = floatPreferencesKey("offset_y_dp")
        val LANDSCAPE_OFFSET_X_DP = floatPreferencesKey("landscape_offset_x_dp")
        val LANDSCAPE_OFFSET_Y_DP = floatPreferencesKey("landscape_offset_y_dp")
        val EXPANDED_OFFSET_X_DP = floatPreferencesKey("expanded_offset_x_dp")
        val EXPANDED_OFFSET_Y_DP = floatPreferencesKey("expanded_offset_y_dp")
        val WIDTH_PERCENT = intPreferencesKey("width_percent")
        val COMPACT_HEIGHT_DP = intPreferencesKey("compact_height_dp")
        val EXPANDED_WIDTH_DP = intPreferencesKey("expanded_width_dp")
        val EXPANDED_HEIGHT_DP = intPreferencesKey("expanded_height_dp")
        val AUTO_COLLAPSE_SECONDS = intPreferencesKey("auto_collapse_seconds")
        val MEMORY_DURATION_SECONDS = intPreferencesKey("memory_duration_seconds")
        val LOCK_CAMERA_ORIENTATION = booleanPreferencesKey("lock_camera_orientation")
        val CHARGING_DISPLAY_MODE = stringPreferencesKey("charging_display_mode")
        val DUAL_SPLIT_ENABLED = booleanPreferencesKey("dual_split_enabled")
        val DUAL_ISLAND_SIDE = stringPreferencesKey("dual_island_side")
        val HIDE_IN_FULLSCREEN = booleanPreferencesKey("hide_in_fullscreen")
        val HIDE_ON_LOCK_SCREEN = booleanPreferencesKey("hide_on_lock_screen")
        val APPEARANCE_LOCKED = booleanPreferencesKey("appearance_locked")
        val PRIORITY_ORDER = stringPreferencesKey("priority_order")
        val PET_SHORTCUT_PACKAGES = stringPreferencesKey("pet_shortcut_packages")
        val CAMERA_ENABLED = booleanPreferencesKey("camera_enabled")
        val CAMERA_DIAMETER_DP = intPreferencesKey("camera_diameter_dp")
        val CAMERA_OFFSET_X_DP = floatPreferencesKey("camera_offset_x_dp")
        val CAMERA_OFFSET_Y_DP = floatPreferencesKey("camera_offset_y_dp")

        val GESTURE_SINGLE = stringPreferencesKey("gesture_single")
        val GESTURE_SINGLE_APP = stringPreferencesKey("gesture_single_app")
        val GESTURE_DOUBLE = stringPreferencesKey("gesture_double")
        val GESTURE_DOUBLE_APP = stringPreferencesKey("gesture_double_app")
        val GESTURE_LONG = stringPreferencesKey("gesture_long")
        val GESTURE_LONG_APP = stringPreferencesKey("gesture_long_app")
        val GESTURE_HAPTIC = booleanPreferencesKey("gesture_haptic")

        val EVT_MEDIA = booleanPreferencesKey("evt_media")
        val EVT_CALLS = booleanPreferencesKey("evt_calls")
        val EVT_NOTIFICATIONS = booleanPreferencesKey("evt_notifications")
        val EVT_NAV = booleanPreferencesKey("evt_nav")
        val EVT_PROGRESS = booleanPreferencesKey("evt_progress")
        val EVT_TIMER = booleanPreferencesKey("evt_timer")
        val EVT_SCREEN_RECORD = booleanPreferencesKey("evt_screen_record")
        val EVT_CHARGING = booleanPreferencesKey("evt_charging")
        val EVT_LOW_BATTERY = booleanPreferencesKey("evt_low_battery")
        val EVT_FLASHLIGHT = booleanPreferencesKey("evt_flashlight")
        val EVT_WIFI = booleanPreferencesKey("evt_wifi")
        val EVT_MOBILE_DATA = booleanPreferencesKey("evt_mobile_data")
        val EVT_HEADPHONES = booleanPreferencesKey("evt_headphones")
        val EVT_RINGER = booleanPreferencesKey("evt_ringer")
        val EVT_BLUETOOTH = booleanPreferencesKey("evt_bluetooth")
        val EVT_AIRPLANE = booleanPreferencesKey("evt_airplane")
        val EVT_HOTSPOT = booleanPreferencesKey("evt_hotspot")
        val EVT_VPN = booleanPreferencesKey("evt_vpn")
        val EVT_DND = booleanPreferencesKey("evt_dnd")
        val EVT_BRIGHTNESS = booleanPreferencesKey("evt_brightness")
        val EVT_DARK_MODE = booleanPreferencesKey("evt_dark_mode")
        val EVT_AUTO_ROTATE = booleanPreferencesKey("evt_auto_rotate")
        val EVT_USB = booleanPreferencesKey("evt_usb")
        val NOTIF_ALLOWLIST_MODE = booleanPreferencesKey("notif_allowlist_mode")
        val FILTERED_NOTIF_PACKAGES = stringSetPreferencesKey("filtered_notif_packages")
        val HIDDEN_OVERLAY_PACKAGES = stringSetPreferencesKey("hidden_overlay_packages")
    }

    val isOverlayEnabled: Flow<Boolean> = context.BeeByteDataStore.data.map { prefs ->
        prefs[Keys.OVERLAY_ENABLED] ?: false
    }

    val positionOffset: Flow<IslandPositionOffset> = context.BeeByteDataStore.data.map { prefs ->
        IslandPositionOffset(
            xDp = prefs[Keys.OFFSET_X_DP] ?: 0f,
            yDp = prefs[Keys.OFFSET_Y_DP] ?: 4f
        )
    }

    val landscapeOffset: Flow<IslandPositionOffset> = context.BeeByteDataStore.data.map { prefs ->
        IslandPositionOffset(
            xDp = prefs[Keys.LANDSCAPE_OFFSET_X_DP] ?: 0f,
            yDp = prefs[Keys.LANDSCAPE_OFFSET_Y_DP] ?: 4f
        )
    }

    val expandedOffset: Flow<IslandPositionOffset> = context.BeeByteDataStore.data.map { prefs ->
        IslandPositionOffset(
            xDp = prefs[Keys.EXPANDED_OFFSET_X_DP] ?: 0f,
            yDp = prefs[Keys.EXPANDED_OFFSET_Y_DP] ?: 6f
        )
    }

    val appearanceConfig: Flow<IslandAppearanceConfig> = context.BeeByteDataStore.data.map { prefs ->
        IslandAppearanceConfig(
            widthPercent = prefs[Keys.WIDTH_PERCENT]
                ?: IslandAppearanceConfig.DEFAULT_WIDTH_PERCENT,
            compactHeightDp = prefs[Keys.COMPACT_HEIGHT_DP]
                ?: IslandAppearanceConfig.DEFAULT_COMPACT_HEIGHT_DP,
            expandedWidthDp = prefs[Keys.EXPANDED_WIDTH_DP]
                ?: IslandAppearanceConfig.DEFAULT_EXPANDED_WIDTH_DP,
            expandedHeightDp = prefs[Keys.EXPANDED_HEIGHT_DP]
                ?: IslandAppearanceConfig.DEFAULT_EXPANDED_HEIGHT_DP,
            autoCollapseSeconds = prefs[Keys.AUTO_COLLAPSE_SECONDS]
                ?: IslandAppearanceConfig.DEFAULT_AUTO_COLLAPSE_SECONDS,
            memoryDurationSeconds = prefs[Keys.MEMORY_DURATION_SECONDS]
                ?: IslandAppearanceConfig.DEFAULT_MEMORY_DURATION_SECONDS,
            lockToCameraOrientation = prefs[Keys.LOCK_CAMERA_ORIENTATION] ?: true,
            chargingDisplayMode = parseEnum(
                prefs[Keys.CHARGING_DISPLAY_MODE],
                ChargingDisplayMode.BRIEF_5S
            ),
            dualSplitEnabled = true,
            dualIslandSide = parseEnum(prefs[Keys.DUAL_ISLAND_SIDE], DualIslandSide.LEFT),
            hideInFullscreen = prefs[Keys.HIDE_IN_FULLSCREEN] ?: false,
            hideOnLockScreen = prefs[Keys.HIDE_ON_LOCK_SCREEN] ?: false,
            isAppearanceLocked = prefs[Keys.APPEARANCE_LOCKED] ?: false
        ).clamped()
    }

    val cameraCutout: Flow<CameraCutoutConfig> = context.BeeByteDataStore.data.map { prefs ->
        CameraCutoutConfig(
            enabled = prefs[Keys.CAMERA_ENABLED] ?: true,
            diameterDp = prefs[Keys.CAMERA_DIAMETER_DP] ?: CameraCutoutConfig.DEFAULT_DIAMETER_DP,
            offsetXDp = prefs[Keys.CAMERA_OFFSET_X_DP] ?: 0f,
            offsetYDp = prefs[Keys.CAMERA_OFFSET_Y_DP] ?: CameraCutoutConfig.DEFAULT_OFFSET_Y_DP
        ).clamped()
    }

    val gestureConfig: Flow<GestureConfig> = context.BeeByteDataStore.data.map { prefs ->
        GestureConfig(
            singleTap = parseGestureAction(
                prefs[Keys.GESTURE_SINGLE],
                IslandGestureAction.EXPAND_OR_COLLAPSE
            ),
            singleTapAppPackage = prefs[Keys.GESTURE_SINGLE_APP]?.takeIf { it.isNotBlank() },
            doubleTap = parseGestureAction(
                prefs[Keys.GESTURE_DOUBLE],
                IslandGestureAction.NONE
            ),
            doubleTapAppPackage = prefs[Keys.GESTURE_DOUBLE_APP]?.takeIf { it.isNotBlank() },
            longPress = parseGestureAction(
                prefs[Keys.GESTURE_LONG],
                IslandGestureAction.OPEN_ACTIVE_APP
            ),
            longPressAppPackage = prefs[Keys.GESTURE_LONG_APP]?.takeIf { it.isNotBlank() },
            hapticFeedbackEnabled = prefs[Keys.GESTURE_HAPTIC] ?: true
        )
    }

    val eventToggles: Flow<EventTogglesConfig> = context.BeeByteDataStore.data.map { prefs ->
        EventTogglesConfig(
            mediaEnabled = prefs[Keys.EVT_MEDIA] ?: true,
            callsEnabled = prefs[Keys.EVT_CALLS] ?: true,
            notificationsEnabled = prefs[Keys.EVT_NOTIFICATIONS] ?: true,
            navigationEnabled = prefs[Keys.EVT_NAV] ?: true,
            progressEnabled = prefs[Keys.EVT_PROGRESS] ?: true,
            timerEnabled = prefs[Keys.EVT_TIMER] ?: true,
            screenRecordingEnabled = prefs[Keys.EVT_SCREEN_RECORD] ?: true,
            chargingEnabled = prefs[Keys.EVT_CHARGING] ?: true,
            lowBatteryEnabled = prefs[Keys.EVT_LOW_BATTERY] ?: true,
            flashlightEnabled = prefs[Keys.EVT_FLASHLIGHT] ?: true,
            wifiAlertsEnabled = prefs[Keys.EVT_WIFI] ?: true,
            mobileDataAlertsEnabled = prefs[Keys.EVT_MOBILE_DATA] ?: true,
            headphoneAlertsEnabled = prefs[Keys.EVT_HEADPHONES] ?: true,
            ringerModeAlertsEnabled = prefs[Keys.EVT_RINGER] ?: true,
            bluetoothAlertsEnabled = prefs[Keys.EVT_BLUETOOTH] ?: true,
            airplaneAlertsEnabled = prefs[Keys.EVT_AIRPLANE] ?: true,
            hotspotAlertsEnabled = prefs[Keys.EVT_HOTSPOT] ?: true,
            vpnAlertsEnabled = prefs[Keys.EVT_VPN] ?: true,
            dndAlertsEnabled = prefs[Keys.EVT_DND] ?: true,
            adaptiveBrightnessAlertsEnabled = prefs[Keys.EVT_BRIGHTNESS] ?: true,
            darkModeAlertsEnabled = prefs[Keys.EVT_DARK_MODE] ?: true,
            autoRotateAlertsEnabled = prefs[Keys.EVT_AUTO_ROTATE] ?: true,
            usbAlertsEnabled = prefs[Keys.EVT_USB] ?: true,
            notificationAllowlistMode = prefs[Keys.NOTIF_ALLOWLIST_MODE] ?: false,
            filteredNotificationPackages = prefs[Keys.FILTERED_NOTIF_PACKAGES].orEmpty(),
            hiddenOverlayPackages = prefs[Keys.HIDDEN_OVERLAY_PACKAGES].orEmpty()
        )
    }

    val priorityOrder: Flow<List<ActivitySource>> = context.BeeByteDataStore.data.map { prefs ->
        val raw = prefs[Keys.PRIORITY_ORDER].orEmpty()
        if (raw.isBlank()) {
            DEFAULT_ACTIVITY_PRIORITY_ORDER
        } else {
            val parsed = raw.split('|')
                .mapNotNull { token -> ActivitySource.entries.firstOrNull { it.name == token.trim() } }
            normalizePriorityOrder(parsed)
        }
    }

    val petShortcuts: Flow<List<String>> = context.BeeByteDataStore.data.map { prefs ->
        val raw = prefs[Keys.PET_SHORTCUT_PACKAGES].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            raw.split('|')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(IslandAppearanceConfig.MAX_PET_SHORTCUTS)
        }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.BeeByteDataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun setPositionOffset(offset: IslandPositionOffset) {
        context.BeeByteDataStore.edit {
            it[Keys.OFFSET_X_DP] = offset.xDp
            it[Keys.OFFSET_Y_DP] = offset.yDp
        }
    }

    suspend fun setLandscapeOffset(offset: IslandPositionOffset) {
        context.BeeByteDataStore.edit {
            it[Keys.LANDSCAPE_OFFSET_X_DP] = offset.xDp
            it[Keys.LANDSCAPE_OFFSET_Y_DP] = offset.yDp
        }
    }

    suspend fun setExpandedOffset(offset: IslandPositionOffset) {
        context.BeeByteDataStore.edit {
            it[Keys.EXPANDED_OFFSET_X_DP] = offset.xDp
            it[Keys.EXPANDED_OFFSET_Y_DP] = offset.yDp
        }
    }

    suspend fun setAppearanceConfig(config: IslandAppearanceConfig) {
        val safe = config.clamped()
        context.BeeByteDataStore.edit {
            it[Keys.WIDTH_PERCENT] = safe.widthPercent
            it[Keys.COMPACT_HEIGHT_DP] = safe.compactHeightDp
            it[Keys.EXPANDED_WIDTH_DP] = safe.expandedWidthDp
            it[Keys.EXPANDED_HEIGHT_DP] = safe.expandedHeightDp
            it[Keys.AUTO_COLLAPSE_SECONDS] = safe.autoCollapseSeconds
            it[Keys.MEMORY_DURATION_SECONDS] = safe.memoryDurationSeconds
            it[Keys.LOCK_CAMERA_ORIENTATION] = safe.lockToCameraOrientation
            it[Keys.CHARGING_DISPLAY_MODE] = safe.chargingDisplayMode.name
            it[Keys.DUAL_SPLIT_ENABLED] = true
            it[Keys.DUAL_ISLAND_SIDE] = safe.dualIslandSide.name
            it[Keys.HIDE_IN_FULLSCREEN] = safe.hideInFullscreen
            it[Keys.HIDE_ON_LOCK_SCREEN] = safe.hideOnLockScreen
            it[Keys.APPEARANCE_LOCKED] = safe.isAppearanceLocked
        }
    }

    suspend fun setPriorityOrder(order: List<ActivitySource>) {
        val normalized = normalizePriorityOrder(order)
        context.BeeByteDataStore.edit {
            it[Keys.PRIORITY_ORDER] = normalized.joinToString("|") { src -> src.name }
        }
    }

    suspend fun setCameraCutout(config: CameraCutoutConfig) {
        val safe = config.clamped()
        context.BeeByteDataStore.edit {
            it[Keys.CAMERA_ENABLED] = safe.enabled
            it[Keys.CAMERA_DIAMETER_DP] = safe.diameterDp
            it[Keys.CAMERA_OFFSET_X_DP] = safe.offsetXDp
            it[Keys.CAMERA_OFFSET_Y_DP] = safe.offsetYDp
        }
    }

    suspend fun setGestureConfig(config: GestureConfig) {
        context.BeeByteDataStore.edit {
            it[Keys.GESTURE_SINGLE] = config.singleTap.name
            it[Keys.GESTURE_SINGLE_APP] = config.singleTapAppPackage.orEmpty()
            it[Keys.GESTURE_DOUBLE] = config.doubleTap.name
            it[Keys.GESTURE_DOUBLE_APP] = config.doubleTapAppPackage.orEmpty()
            it[Keys.GESTURE_LONG] = config.longPress.name
            it[Keys.GESTURE_LONG_APP] = config.longPressAppPackage.orEmpty()
            it[Keys.GESTURE_HAPTIC] = config.hapticFeedbackEnabled
        }
    }

    suspend fun setEventToggles(toggles: EventTogglesConfig) {
        context.BeeByteDataStore.edit {
            it[Keys.EVT_MEDIA] = toggles.mediaEnabled
            it[Keys.EVT_CALLS] = toggles.callsEnabled
            it[Keys.EVT_NOTIFICATIONS] = toggles.notificationsEnabled
            it[Keys.EVT_NAV] = toggles.navigationEnabled
            it[Keys.EVT_PROGRESS] = toggles.progressEnabled
            it[Keys.EVT_TIMER] = toggles.timerEnabled
            it[Keys.EVT_SCREEN_RECORD] = toggles.screenRecordingEnabled
            it[Keys.EVT_CHARGING] = toggles.chargingEnabled
            it[Keys.EVT_LOW_BATTERY] = toggles.lowBatteryEnabled
            it[Keys.EVT_FLASHLIGHT] = toggles.flashlightEnabled
            it[Keys.EVT_WIFI] = toggles.wifiAlertsEnabled
            it[Keys.EVT_MOBILE_DATA] = toggles.mobileDataAlertsEnabled
            it[Keys.EVT_HEADPHONES] = toggles.headphoneAlertsEnabled
            it[Keys.EVT_RINGER] = toggles.ringerModeAlertsEnabled
            it[Keys.EVT_BLUETOOTH] = toggles.bluetoothAlertsEnabled
            it[Keys.EVT_AIRPLANE] = toggles.airplaneAlertsEnabled
            it[Keys.EVT_HOTSPOT] = toggles.hotspotAlertsEnabled
            it[Keys.EVT_VPN] = toggles.vpnAlertsEnabled
            it[Keys.EVT_DND] = toggles.dndAlertsEnabled
            it[Keys.EVT_BRIGHTNESS] = toggles.adaptiveBrightnessAlertsEnabled
            it[Keys.EVT_DARK_MODE] = toggles.darkModeAlertsEnabled
            it[Keys.EVT_AUTO_ROTATE] = toggles.autoRotateAlertsEnabled
            it[Keys.EVT_USB] = toggles.usbAlertsEnabled
            it[Keys.NOTIF_ALLOWLIST_MODE] = toggles.notificationAllowlistMode
            it[Keys.FILTERED_NOTIF_PACKAGES] = toggles.filteredNotificationPackages
            it[Keys.HIDDEN_OVERLAY_PACKAGES] = toggles.hiddenOverlayPackages
        }
    }

    suspend fun setPetShortcuts(packages: List<String>) {
        val clean = packages
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(IslandAppearanceConfig.MAX_PET_SHORTCUTS)
        context.BeeByteDataStore.edit {
            it[Keys.PET_SHORTCUT_PACKAGES] = clean.joinToString("|")
        }
    }

    private fun parseGestureAction(raw: String?, fallback: IslandGestureAction): IslandGestureAction {
        return IslandGestureAction.entries.firstOrNull { it.name == raw } ?: fallback
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
