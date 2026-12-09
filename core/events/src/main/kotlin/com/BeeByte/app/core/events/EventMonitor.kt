package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.ActivitySource

/**
 * Contract for modular OS event monitors (Battery, Media, Notifications, Calls, Timers).
 *
 * Each monitor starts/stops cleanly and degrades gracefully if its optional permission is absent.
 */
interface EventMonitor {
    val source: ActivitySource
    fun start()
    fun stop()
}
