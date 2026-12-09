package com.BeeByte.app.core.overlay

import android.accessibilityservice.AccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bridge exposing the bound [AccessibilityService] instance, current foreground package,
 * and fullscreen signal without storing or reading any screen content.
 */
object AccessibilityOverlayHost {
    private val _service = MutableStateFlow<AccessibilityService?>(null)
    val service: StateFlow<AccessibilityService?> = _service.asStateFlow()

    private val _foregroundPackage = MutableStateFlow<String?>(null)
    val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

    private val _isFullscreenWindow = MutableStateFlow(false)
    val isFullscreenWindow: StateFlow<Boolean> = _isFullscreenWindow.asStateFlow()

    fun attach(service: AccessibilityService) {
        _service.value = service
    }

    fun detach(service: AccessibilityService) {
        if (_service.value === service) {
            _service.value = null
            _foregroundPackage.value = null
            _isFullscreenWindow.value = false
        }
    }

    fun updateWindowState(packageName: String?) {
        if (!packageName.isNullOrBlank()) {
            _foregroundPackage.value = packageName
        }
    }

    fun updateFullscreen(isFullScreen: Boolean) {
        _isFullscreenWindow.value = isFullScreen
    }

    fun isConnected(): Boolean = _service.value != null

    fun takeScreenshot(): Boolean {
        val acc = _service.value ?: return false
        return runCatching {
            acc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
        }.getOrDefault(false)
    }
}
