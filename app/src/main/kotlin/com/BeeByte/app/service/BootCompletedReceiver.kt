package com.BeeByte.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.BeeByte.app.core.data.OverlayPreferencesRepository
import com.BeeByte.app.permissions.PermissionChecker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores the BeeByte Live Activities foreground service after device reboot or app update
 * when the user previously enabled it and core permissions are granted.
 */
@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var preferencesRepository: OverlayPreferencesRepository
    @Inject lateinit var permissionChecker: PermissionChecker

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                val enabled = preferencesRepository.isOverlayEnabled.first()
                if (enabled && permissionChecker.currentState().isCoreReady) {
                    runCatching {
                        context.startForegroundService(
                            OverlayForegroundService.createStartIntent(context)
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
