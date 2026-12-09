package com.BeeByte.app.core.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Privacy-safe AccessibilityService (`canRetrieveWindowContent="false"`) used solely so BeeByte
 * can display its Dynamic Island with `TYPE_ACCESSIBILITY_OVERLAY` (highest Z-index above the
 * status bar), trigger global screenshot gestures, and observe foreground app/fullscreen state.
 */
class BeeByteAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityOverlayHost.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (pkg != null && pkg != "com.android.systemui") {
                AccessibilityOverlayHost.updateWindowState(packageName = pkg)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        AccessibilityOverlayHost.detach(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AccessibilityOverlayHost.detach(this)
        super.onDestroy()
    }
}
