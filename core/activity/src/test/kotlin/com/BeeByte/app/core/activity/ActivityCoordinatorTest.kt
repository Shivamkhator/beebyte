package com.BeeByte.app.core.activity

import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.IslandPresentationMode
import com.BeeByte.app.core.model.LiveActivity
import com.BeeByte.app.core.model.OverlayServiceStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivityCoordinatorTest {

    @Test
    fun `upserting higher priority activity preempts lower priority and restores on removal`() = runTest {
        val coordinator = ActivityCoordinator()
        val media = LiveActivity(
            id = ActivityId("media:demo"),
            source = ActivitySource.MEDIA,
            priority = ActivityPriority.NORMAL,
            title = "Playing Track",
            updatedAtEpochMs = 100L
        )
        val call = LiveActivity(
            id = ActivityId("call:incoming"),
            source = ActivitySource.CALL,
            priority = ActivityPriority.CRITICAL,
            title = "Incoming Call",
            updatedAtEpochMs = 200L
        )

        coordinator.upsertActivity(media)
        assertEquals(media.id, coordinator.uiState.value.primaryActivity?.id)
        assertEquals(IslandPresentationMode.COMPACT, coordinator.uiState.value.presentationMode)

        coordinator.upsertActivity(call)
        assertEquals(call.id, coordinator.uiState.value.primaryActivity?.id)
        assertEquals(media.id, coordinator.uiState.value.secondaryActivity?.id)
        assertEquals(IslandPresentationMode.DUAL_SPLIT, coordinator.uiState.value.presentationMode)

        coordinator.removeActivity(call.id)
        assertEquals(media.id, coordinator.uiState.value.primaryActivity?.id)
        assertNull(coordinator.uiState.value.secondaryActivity)
        assertEquals(IslandPresentationMode.COMPACT, coordinator.uiState.value.presentationMode)

        coordinator.removeActivity(media.id)
        assertNull(coordinator.uiState.value.primaryActivity)
        assertEquals(IslandPresentationMode.IDLE, coordinator.uiState.value.presentationMode)
    }

    @Test
    fun `service status updates independently of active activity`() = runTest {
        val coordinator = ActivityCoordinator()
        coordinator.setServiceStatus(OverlayServiceStatus.RUNNING)
        assertEquals(OverlayServiceStatus.RUNNING, coordinator.uiState.value.serviceStatus)
    }

    @Test
    fun `equal priority activities favor most recently updated item`() = runTest {
        val coordinator = ActivityCoordinator()
        val older = LiveActivity(
            id = ActivityId("notif:1"),
            source = ActivitySource.NOTIFICATION,
            priority = ActivityPriority.NORMAL,
            title = "Older",
            updatedAtEpochMs = 100L
        )
        val newer = LiveActivity(
            id = ActivityId("notif:2"),
            source = ActivitySource.NOTIFICATION,
            priority = ActivityPriority.NORMAL,
            title = "Newer",
            updatedAtEpochMs = 300L
        )

        coordinator.upsertActivity(older)
        coordinator.upsertActivity(newer)
        assertEquals(newer.id, coordinator.uiState.value.primaryActivity?.id)
        assertEquals(2, coordinator.uiState.value.activeActivities.size)

        coordinator.cyclePrimaryActivity(1)
        assertEquals(older.id, coordinator.uiState.value.primaryActivity?.id)

        // Cycling past last activity reaches Blank (default) mode while keeping activities active
        coordinator.cyclePrimaryActivity(1)
        assertNull(coordinator.uiState.value.primaryActivity)
        assertEquals(true, coordinator.uiState.value.isBlankMode)
        assertEquals(2, coordinator.uiState.value.activeActivities.size)

        coordinator.cyclePrimaryActivity(1)
        assertEquals(newer.id, coordinator.uiState.value.primaryActivity?.id)
        assertEquals(false, coordinator.uiState.value.isBlankMode)

        coordinator.clearAll()
        assertNull(coordinator.uiState.value.primaryActivity)
        assertEquals(0, coordinator.uiState.value.activeActivities.size)
        assertEquals(IslandPresentationMode.IDLE, coordinator.uiState.value.presentationMode)
    }
}
