package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.NotificationActionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveActivityNotificationMappersTest {

    @Test
    fun `parses zomato and swiggy ongoing delivery progress notifications`() {
        val raw = RawNotificationSnapshot(
            key = "0|com.application.zomato|10",
            packageName = "com.application.zomato",
            category = "progress",
            isOngoing = true,
            title = "Arriving in 12 mins",
            text = "Delivery partner is on the way",
            bigText = null,
            subText = "Order #412",
            infoText = null,
            progress = 72,
            progressMax = 100
        )

        val payload = LiveActivityNotificationMappers.parseProgress(raw)
        assertNotNull(payload)
        assertEquals("Zomato", payload!!.appName)
        assertEquals("Arriving in 12 mins", payload.title)
        assertEquals(72, payload.progress)
        assertEquals(100, payload.maxProgress)
    }

    @Test
    fun `parses whatsapp file sharing and upload progress notifications`() {
        val transfer = RawNotificationSnapshot(
            key = "0|com.whatsapp|55",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            category = "progress",
            isOngoing = false,
            title = "Sending video to Alex",
            text = "45%",
            bigText = null,
            subText = null,
            infoText = null,
            progress = 45,
            progressMax = 100
        )
        val payload = LiveActivityNotificationMappers.parseProgress(transfer)
        assertNotNull(payload)
        assertEquals("WhatsApp", payload!!.appName)
        assertEquals(45, payload.progress)
        assertEquals(100, payload.maxProgress)

        val indeterminateShare = RawNotificationSnapshot(
            key = "0|com.whatsapp|56",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            category = null,
            isOngoing = true,
            title = "Sending document",
            text = "Uploading presentation.pdf",
            bigText = null,
            subText = null,
            infoText = null,
            progress = 0,
            progressMax = 0,
            progressIndeterminate = true
        )
        val indetPayload = LiveActivityNotificationMappers.parseProgress(indeterminateShare)
        assertNotNull(indetPayload)
        assertTrue(indetPayload!!.indeterminate)
    }

    @Test
    fun `parses clock countdown timer notification`() {
        val raw = RawNotificationSnapshot(
            key = "0|com.google.android.deskclock|2",
            packageName = "com.google.android.deskclock",
            category = "alarm",
            isOngoing = true,
            title = "Tea timer",
            text = "04:16",
            bigText = null,
            subText = null,
            infoText = null,
            usesChronometer = true,
            chronometerCountDown = true,
            whenEpochMs = 1_060_000L,
            nowEpochMs = 1_000_000L,
            nowElapsedRealtimeMs = 500_000L
        )

        val clock = LiveActivityNotificationMappers.parseClock(raw)
        assertNotNull(clock)
        assertTrue(clock!!.isCountDown)
        assertEquals("Tea timer", clock.label)
        assertEquals(560_000L, clock.baseElapsedRealtimeMs)
    }

    @Test
    fun `ignores generic messaging notifications for both progress and clock`() {
        val chat = RawNotificationSnapshot(
            key = "0|com.whatsapp|99",
            packageName = "com.whatsapp",
            category = "msg",
            isOngoing = false,
            title = "Alex",
            text = "Hey there!",
            bigText = null,
            subText = null,
            infoText = null
        )

        assertNull(LiveActivityNotificationMappers.parseProgress(chat))
        assertNull(LiveActivityNotificationMappers.parseClock(chat))
    }

    @Test
    fun `parses incoming call notification with answer and decline actions`() {
        val raw = RawNotificationSnapshot(
            key = "0|com.google.android.dialer|7",
            packageName = "com.google.android.dialer",
            appName = "Phone",
            category = "call",
            isOngoing = true,
            title = "Maya Lin",
            text = "Incoming call",
            bigText = null,
            subText = null,
            infoText = null,
            actions = listOf(
                NotificationActionSpec("0", "Decline"),
                NotificationActionSpec("1", "Answer")
            )
        )

        val call = LiveActivityNotificationMappers.parseCall(raw)
        assertNotNull(call)
        assertEquals("Maya Lin", call!!.callerName)
        assertTrue(call.isIncoming)
        assertEquals(2, call.actions.size)
    }

    @Test
    fun `parses rich notification and extracts otp code`() {
        val raw = RawNotificationSnapshot(
            key = "0|com.google.android.apps.messaging|55",
            packageName = "com.google.android.apps.messaging",
            appName = "Messages",
            category = "msg",
            isOngoing = false,
            title = "Bank Alert",
            text = "Your verification code is 492817. Do not share it.",
            bigText = null,
            subText = null,
            infoText = null,
            actions = listOf(NotificationActionSpec("0", "Reply", hasRemoteInput = true))
        )

        val notif = LiveActivityNotificationMappers.parseRichNotification(raw)
        assertNotNull(notif)
        assertEquals("Messages", notif!!.appName)
        assertEquals("492817", notif.otpCode)
        assertTrue(notif.actions.first().hasRemoteInput)
        assertFalse(notif.actions.isEmpty())
    }

    @Test
    fun `parses system screen recording notification without misclassifying as timer`() {
        val raw = RawNotificationSnapshot(
            key = "0|com.android.systemui|19",
            packageName = "com.android.systemui",
            appName = "System UI",
            category = "sys",
            isOngoing = true,
            title = "Recording screen",
            text = "Tap to stop",
            bigText = null,
            subText = null,
            infoText = null,
            usesChronometer = true,
            whenEpochMs = 1_000_000L,
            nowEpochMs = 1_010_000L,
            nowElapsedRealtimeMs = 500_000L
        )

        val rec = LiveActivityNotificationMappers.parseScreenRecord(raw)
        assertNotNull(rec)
        assertFalse(rec!!.isCast)
        assertNull(LiveActivityNotificationMappers.parseClock(raw))
    }
}
