package com.BeeByte.app.ui

import com.BeeByte.app.core.model.OverlayPermissionState
import com.BeeByte.app.core.model.OverlayServiceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiStateTest {

    @Test
    fun `default home ui state starts stopped and requires overlay permission`() {
        val state = HomeUiState()
        assertFalse(state.permissions.isCoreReady)
        assertEquals(OverlayServiceStatus.STOPPED, state.islandState.serviceStatus)
    }

    @Test
    fun `core becomes ready as soon as overlay permission is granted`() {
        val state = HomeUiState(
            permissions = OverlayPermissionState(
                canDrawOverlays = true,
                notificationListenerEnabled = false
            )
        )
        assertTrue(state.permissions.isCoreReady)
    }
}
