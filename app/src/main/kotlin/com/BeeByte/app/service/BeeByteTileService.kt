package com.BeeByte.app.service

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.BeeByte.app.R
import com.BeeByte.app.core.activity.ActivityCoordinator
import com.BeeByte.app.core.model.OverlayServiceStatus
import com.BeeByte.app.permissions.PermissionChecker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Android Quick Settings tile to toggle BeeByte Live Activities without opening the companion app.
 */
@AndroidEntryPoint
class BeeByteTileService : TileService() {

    @Inject lateinit var activityCoordinator: ActivityCoordinator
    @Inject lateinit var permissionChecker: PermissionChecker

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val isRunning = activityCoordinator.uiState.value.serviceStatus == OverlayServiceStatus.RUNNING
        if (isRunning) {
            runCatching { startService(OverlayForegroundService.createStopIntent(this)) }
        } else if (permissionChecker.currentState().isCoreReady) {
            runCatching { startForegroundService(OverlayForegroundService.createStartIntent(this)) }
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val permsReady = permissionChecker.currentState().isCoreReady
        val isRunning = activityCoordinator.uiState.value.serviceStatus == OverlayServiceStatus.RUNNING
        tile.icon = Icon.createWithResource(this, R.drawable.ic_beebyte_notification)
        tile.label = getString(R.string.app_name)
        tile.state = when {
            !permsReady -> Tile.STATE_UNAVAILABLE
            isRunning -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.subtitle = when {
            !permsReady -> "Setup needed"
            isRunning -> "Active"
            else -> "Off"
        }
        tile.updateTile()
    }
}
