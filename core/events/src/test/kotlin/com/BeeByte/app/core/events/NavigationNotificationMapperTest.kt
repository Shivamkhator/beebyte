package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.NavigationManeuver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationNotificationMapperTest {

    @Test
    fun `parses google maps turn by turn notification with distance and eta`() {
        val raw = RawNavigationNotification(
            key = "0|com.google.android.apps.maps|1",
            packageName = "com.google.android.apps.maps",
            category = "navigation",
            isOngoing = true,
            title = "250 m",
            text = "Turn right onto MG Road",
            subText = "14 min (4.2 km) • 7:52 PM",
            infoText = null,
            progress = 40,
            progressMax = 100
        )

        val payload = NavigationNotificationMapper.toPayload(raw)
        assertNotNull(payload)
        assertEquals("Turn right", payload!!.instruction)
        assertEquals("250 m", payload.distanceText)
        assertEquals(NavigationManeuver.RIGHT, payload.maneuver)
        assertEquals("Google Maps", payload.appName)
        assertEquals(0.4f, payload.progressFraction!!, 0.01f)
    }

    @Test
    fun `ignores non navigation ongoing notifications`() {
        val raw = RawNavigationNotification(
            key = "0|com.spotify.music|2",
            packageName = "com.spotify.music",
            category = "transport",
            isOngoing = true,
            title = "Track Name",
            text = "Artist",
            subText = null,
            infoText = null
        )

        assertNull(NavigationNotificationMapper.toPayload(raw))
    }

    @Test
    fun `classifies roundabout slight left uturn and arrived maneuvers`() {
        assertEquals(
            NavigationManeuver.SLIGHT_LEFT,
            NavigationNotificationMapper.classifyManeuver("keep left at the fork")
        )
        assertEquals(
            NavigationManeuver.UTURN,
            NavigationNotificationMapper.classifyManeuver("make a u-turn onto oak ave")
        )
        assertEquals(
            NavigationManeuver.ROUNDABOUT,
            NavigationNotificationMapper.classifyManeuver("take the 2nd exit at roundabout")
        )
        assertEquals(
            NavigationManeuver.ARRIVED,
            NavigationNotificationMapper.classifyManeuver("arrived at destination")
        )
    }

    @Test
    fun `extracts head north steps and destination instead of app name`() {
        val raw = RawNavigationNotification(
            key = "0|com.google.android.apps.maps|99",
            packageName = "com.google.android.apps.maps",
            category = "navigation",
            isOngoing = true,
            title = "500 m",
            text = "Head north on Ring Road toward Airport",
            subText = "12 min • 5.6 km • 8:15 PM",
            infoText = "Head north on Ring Road · Then turn right in 400 steps"
        )

        val payload = NavigationNotificationMapper.toPayload(raw)
        assertNotNull(payload)
        assertEquals("Head north", payload!!.instruction)
        assertEquals(NavigationManeuver.STRAIGHT, payload.maneuver)
        assertEquals("Airport", payload.destinationText)
    }
}
