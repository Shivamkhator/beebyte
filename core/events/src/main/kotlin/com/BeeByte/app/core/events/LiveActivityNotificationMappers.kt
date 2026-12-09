package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.CallActivityPayload
import com.BeeByte.app.core.model.ClockActivityPayload
import com.BeeByte.app.core.model.NotificationActionSpec
import com.BeeByte.app.core.model.NotificationActivityPayload
import com.BeeByte.app.core.model.ProgressActivityPayload
import com.BeeByte.app.core.model.ScreenRecordActivityPayload
import java.util.Locale

internal data class RawNotificationSnapshot(
    val key: String,
    val packageName: String,
    val appName: String = "",
    val category: String?,
    val isOngoing: Boolean,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val infoText: String?,
    val progress: Int = 0,
    val progressMax: Int = 0,
    val progressIndeterminate: Boolean = false,
    val usesChronometer: Boolean = false,
    val chronometerCountDown: Boolean = false,
    val whenEpochMs: Long = 0L,
    val nowEpochMs: Long = 0L,
    val nowElapsedRealtimeMs: Long = 0L,
    val actions: List<NotificationActionSpec> = emptyList(),
    val isGroupSummary: Boolean = false
)

/**
 * Pure-Kotlin extractors for ongoing Delivery/Download Progress (Zomato, Swiggy, etc.),
 * Clock/Timer/Stopwatch, Calls, Screen Recording/Cast, and Rich Notification previews + OTPs.
 */
object LiveActivityNotificationMappers {

    private val PROGRESS_APP_NAMES = mapOf(
        "com.application.zomato" to "Zomato",
        "in.swiggy.android" to "Swiggy",
        "com.grofers.customerapp" to "Blinkit",
        "com.zeptonow.app" to "Zepto",
        "com.ubercab.eats" to "Uber Eats",
        "com.ubercab" to "Uber",
        "com.olacabs.customer" to "Ola",
        "com.android.providers.downloads" to "Download"
    )

    private val CLOCK_PACKAGES = setOf(
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.android.deskclock",
        "com.coloros.alarmclock",
        "com.miui.clock"
    )

    private val CALL_PACKAGES = setOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.android.incallui",
        "com.whatsapp",
        "org.telegram.messenger",
        "com.google.android.apps.tachyon",
        "com.discord"
    )

    private val TRANSFER_KEYWORD_REGEX = Regex(
        """\b(?:sending|uploading|sharing|transferring|downloading|backing up|preparing|compressing|receiving)\b""",
        RegexOption.IGNORE_CASE
    )
    private val PERCENT_TEXT_REGEX = Regex("""\b(\d{1,3})\s*%""")
    private val OTP_KEYWORD_REGEX = Regex(
        """\b(?:otp|code|verification|verify|pin|passcode|security code|login code|auth)\b""",
        RegexOption.IGNORE_CASE
    )
    private val OTP_DIGITS_REGEX = Regex("""\b(\d{4,8})\b""")

    internal fun parseProgress(raw: RawNotificationSnapshot): ProgressActivityPayload? {
        if (raw.category == "navigation" || raw.category == "transport" || raw.category == "call") return null

        val title = raw.title?.trim().orEmpty()
        val body = raw.bigText?.trim()?.takeIf { it.isNotEmpty() }
            ?: raw.text?.trim().orEmpty()
        val sub = raw.subText?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return null

        val combined = "$title $body $sub"
        val knownApp = PROGRESS_APP_NAMES[raw.packageName]
        val hasProgressBar = raw.progressMax > 0 || raw.progressIndeterminate
        val isCategoryProgress = raw.category == "progress"
        val looksLikeTransfer = TRANSFER_KEYWORD_REGEX.containsMatchIn(combined)
        val isWhatsApp = raw.packageName == "com.whatsapp" || raw.packageName == "com.whatsapp.w4b"
        val parsedPercent = PERCENT_TEXT_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.toIntOrNull()?.coerceIn(0, 100)

        if (raw.isGroupSummary && !hasProgressBar && !looksLikeTransfer) return null

        val accepted = when {
            isCategoryProgress -> true
            hasProgressBar && (raw.isOngoing || raw.progress < raw.progressMax || raw.progressIndeterminate) -> true
            raw.isOngoing && knownApp != null -> true
            (raw.isOngoing || isWhatsApp) && looksLikeTransfer -> true
            else -> false
        }
        if (!accepted) return null

        val resolvedMax = when {
            raw.progressMax > 0 -> raw.progressMax
            parsedPercent != null -> 100
            else -> 0
        }
        val resolvedProgress = when {
            raw.progressMax > 0 -> raw.progress.coerceAtLeast(0)
            parsedPercent != null -> parsedPercent
            else -> 0
        }
        val resolvedIndeterminate = raw.progressIndeterminate || (resolvedMax == 0 && looksLikeTransfer)

        val appLabel = knownApp ?: raw.appName.ifBlank {
            raw.packageName
                .substringAfterLast('.')
                .replaceFirstChar { it.titlecase(Locale.ROOT) }
                .ifBlank { "Progress" }
        }

        return ProgressActivityPayload(
            appName = appLabel,
            title = title.ifBlank { appLabel },
            subtitle = body.ifBlank { sub },
            progress = resolvedProgress,
            maxProgress = resolvedMax,
            indeterminate = resolvedIndeterminate,
            packageName = raw.packageName,
            notificationKey = raw.key
        )
    }

    internal fun parseClock(raw: RawNotificationSnapshot): ClockActivityPayload? {
        if (!raw.isOngoing) return null
        val isClockPkg = raw.packageName in CLOCK_PACKAGES
        if (!isClockPkg && !raw.usesChronometer) return null
        if (raw.category == "call" || raw.category == "navigation") return null
        if (parseScreenRecord(raw) != null) return null

        val title = raw.title?.trim().orEmpty()
        val body = raw.text?.trim().orEmpty()
        val label = when {
            title.isNotBlank() -> title
            body.isNotBlank() -> body
            raw.chronometerCountDown -> "Timer"
            else -> "Stopwatch"
        }

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        val baseElapsedMs = raw.nowElapsedRealtimeMs + deltaFromNowMs

        val combined = "$title $body".lowercase(Locale.ROOT)
        val isPaused = combined.contains("paused")

        return ClockActivityPayload(
            label = label,
            baseElapsedRealtimeMs = baseElapsedMs,
            isCountDown = raw.chronometerCountDown || combined.contains("timer"),
            isPaused = isPaused,
            packageName = raw.packageName,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseCall(raw: RawNotificationSnapshot): CallActivityPayload? {
        val isCallCategory = raw.category == "call"
        val combinedLower = "${raw.title.orEmpty()} ${raw.text.orEmpty()}".lowercase(Locale.ROOT)
        val hasCallActions = raw.actions.any {
            val t = it.title.lowercase(Locale.ROOT)
            t.contains("answer") || t.contains("decline") || t.contains("hang up") || t.contains("end call")
        }
        val looksLikeCall = isCallCategory ||
            (raw.isOngoing && raw.packageName in CALL_PACKAGES &&
                (hasCallActions || combinedLower.contains("ongoing call") ||
                    combinedLower.contains("incoming call") || combinedLower.contains("calling")))
        if (!looksLikeCall) return null

        val callerName = raw.title?.trim()?.takeIf { it.isNotBlank() }
            ?: raw.appName.ifBlank { "Call" }
        val statusText = raw.text?.trim()?.takeIf { it.isNotBlank() }
            ?: if (hasCallActions && !raw.usesChronometer) "Incoming call" else "Ongoing call"

        val isIncoming = combinedLower.contains("incoming") ||
            raw.actions.any { it.title.lowercase(Locale.ROOT).contains("answer") }
        val isOngoing = !isIncoming || raw.usesChronometer ||
            combinedLower.contains("ongoing") || combinedLower.contains("active")

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        val startElapsedMs = if (raw.usesChronometer || isOngoing) {
            raw.nowElapsedRealtimeMs + deltaFromNowMs
        } else {
            0L
        }

        return CallActivityPayload(
            callerName = callerName,
            statusText = statusText,
            isIncoming = isIncoming,
            isOngoing = isOngoing,
            startElapsedRealtimeMs = startElapsedMs,
            packageName = raw.packageName,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseScreenRecord(raw: RawNotificationSnapshot): ScreenRecordActivityPayload? {
        if (!raw.isOngoing) return null
        if (raw.packageName != "com.android.systemui" &&
            !raw.packageName.contains("screenrecorder", ignoreCase = true) &&
            !raw.packageName.contains("cast", ignoreCase = true)
        ) {
            return null
        }
        val combined = "${raw.title.orEmpty()} ${raw.text.orEmpty()}".lowercase(Locale.ROOT)
        val isRecording = combined.contains("screen record") ||
            combined.contains("recording screen") ||
            (combined.contains("recording") && !combined.contains("voice"))
        val isCast = combined.contains("casting") ||
            combined.contains("cast screen") ||
            combined.contains("screen mirror")
        if (!isRecording && !isCast) return null

        val deltaFromNowMs = if (raw.whenEpochMs > 0L && raw.nowEpochMs > 0L) {
            raw.whenEpochMs - raw.nowEpochMs
        } else {
            0L
        }
        return ScreenRecordActivityPayload(
            label = raw.title?.trim()?.takeIf { it.isNotBlank() }
                ?: if (isCast) "Casting screen" else "Screen recording",
            isCast = isCast,
            startElapsedRealtimeMs = if (raw.usesChronometer) {
                raw.nowElapsedRealtimeMs + deltaFromNowMs
            } else {
                raw.nowElapsedRealtimeMs
            },
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun parseRichNotification(raw: RawNotificationSnapshot): NotificationActivityPayload? {
        if (raw.isGroupSummary || raw.isOngoing) return null
        if (raw.category == "transport" ||
            raw.category == "call" ||
            raw.category == "navigation" ||
            raw.category == "sys" ||
            raw.category == "service"
        ) {
            return null
        }
        if (raw.packageName == "android" || raw.packageName == "com.android.systemui") return null

        val title = raw.title?.trim().orEmpty()
        val body = raw.bigText?.trim()?.takeIf { it.isNotBlank() }
            ?: raw.text?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return null

        val appLabel = raw.appName.ifBlank {
            raw.packageName
                .substringAfterLast('.')
                .replaceFirstChar { it.titlecase(Locale.ROOT) }
                .ifBlank { "Notification" }
        }
        val otp = extractOtpCode(title = title, body = body)

        return NotificationActivityPayload(
            appName = appLabel,
            packageName = raw.packageName,
            title = title.ifBlank { appLabel },
            text = body.ifBlank { raw.subText?.trim().orEmpty() },
            senderName = title.takeIf { it.isNotBlank() && body.isNotBlank() },
            otpCode = otp,
            notificationKey = raw.key,
            actions = raw.actions
        )
    }

    internal fun extractOtpCode(title: String, body: String): String? {
        val combined = "$title $body"
        if (!OTP_KEYWORD_REGEX.containsMatchIn(combined)) return null
        return OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)
    }
}
