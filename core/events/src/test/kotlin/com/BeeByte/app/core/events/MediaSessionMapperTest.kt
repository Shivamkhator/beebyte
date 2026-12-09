package com.BeeByte.app.core.events

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSessionMapperTest {

    @Test
    fun `playing session with valid title produces active media payload`() {
        val payload = MediaSessionMapper.toPayload(
            title = "  Sweden  ",
            artist = "C418",
            packageName = "com.spotify.music",
            playbackStateCode = PlaybackState.STATE_PLAYING
        )
        assertNotNull(payload)
        assertEquals("Sweden", payload?.title)
        assertEquals("C418", payload?.artist)
        assertTrue(payload?.isPlaying == true)
    }

    @Test
    fun `paused session keeps media payload with isPlaying false`() {
        val payload = MediaSessionMapper.toPayload(
            title = "Aria Math",
            artist = null,
            packageName = "com.google.android.apps.youtube.music",
            playbackStateCode = PlaybackState.STATE_PAUSED
        )
        assertNotNull(payload)
        assertFalse(payload?.isPlaying == true)
    }

    @Test
    fun `stopped or blank title sessions return null`() {
        assertNull(
            MediaSessionMapper.toPayload(
                title = "Track",
                artist = "Artist",
                packageName = "pkg",
                playbackStateCode = PlaybackState.STATE_STOPPED
            )
        )
        assertNull(
            MediaSessionMapper.toPayload(
                title = "   ",
                artist = "Artist",
                packageName = "pkg",
                playbackStateCode = PlaybackState.STATE_PLAYING
            )
        )
    }

    @Test
    fun `connecting playback state remains active across track transitions`() {
        assertTrue(MediaSessionMapper.isSessionActive(PlaybackState.STATE_CONNECTING))
        val payload = MediaSessionMapper.toPayload(
            title = "Next Track",
            artist = "Artist",
            packageName = "com.spotify.music",
            playbackStateCode = PlaybackState.STATE_CONNECTING
        )
        assertNotNull(payload)
        assertTrue(payload?.isPlaying == true)
    }

    @Test
    fun `unsupported transport actions disable skip and seek flags`() {
        val payload = MediaSessionMapper.toPayload(
            title = "YouTube Video",
            artist = "Creator",
            packageName = "com.google.android.youtube",
            playbackStateCode = PlaybackState.STATE_PLAYING,
            supportedActionsMask = PlaybackState.ACTION_PLAY_PAUSE
        )
        assertNotNull(payload)
        assertFalse(payload!!.canSkipPrevious)
        assertFalse(payload.canSkipNext)
        assertFalse(payload.canSeek)
    }
}
