package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.NavigationActivityPayload
import com.BeeByte.app.core.model.NavigationManeuver
import java.util.Locale

internal data class RawNavigationNotification(
    val key: String,
    val packageName: String,
    val category: String?,
    val isOngoing: Boolean,
    val title: String?,
    val text: String?,
    val subText: String?,
    val infoText: String?,
    val progress: Int = 0,
    val progressMax: Int = 0
)

/**
 * Pure-Kotlin mapper extracting turn-by-turn Maps/Navigation details from local Android notifications.
 */
object NavigationNotificationMapper {

    private val KNOWN_NAV_PACKAGES = mapOf(
        "com.google.android.apps.maps" to "Google Maps",
        "com.google.android.apps.gmm" to "Google Maps",
        "com.google.android.apps.maps.go" to "Maps Go",
        "com.waze" to "Waze",
        "net.osmand" to "OsmAnd",
        "net.osmand.plus" to "OsmAnd+",
        "com.here.app.maps" to "HERE WeGo",
        "com.mapfactor.navigator" to "Navigator",
        "com.sygic.aura" to "Sygic",
        "com.mappls.mapmyindia" to "Mappls"
    )

    private val DISTANCE_REGEX = Regex(
        """\b(\d+(?:[.,]\d+)?\s?(?:steps?|m|km|mi|ft|yd|miles))\b""",
        RegexOption.IGNORE_CASE
    )

    private val ETA_REGEX = Regex(
        """(\d+\s?(?:hr|hrs|h|min|mins|m)(?:\s+\d+\s?(?:min|mins|m))?(?:\s*[•·-]\s*[^•·]+)?|ETA\s*\S+)""",
        RegexOption.IGNORE_CASE
    )

    private val TOWARD_REGEX = Regex(
        """\b(?:toward|towards|to|dest(?:ination)?[:\s]+)\s+([^•·\n|]+)""",
        RegexOption.IGNORE_CASE
    )

    private val ROAD_SUFFIX_REGEX = Regex(
        """\s+\b(?:on|onto|at|along|via|toward|towards)\b.*$""",
        RegexOption.IGNORE_CASE
    )

    internal fun isNavigationNotification(raw: RawNavigationNotification): Boolean {
        val matchesCategory = raw.category == "navigation"
        val matchesPackage = KNOWN_NAV_PACKAGES.containsKey(raw.packageName)
        if (!matchesCategory && !matchesPackage) return false
        if (!raw.isOngoing && !matchesCategory) return false

        val hasText = !raw.title.isNullOrBlank() || !raw.text.isNullOrBlank()
        if (!hasText) return false

        val combined = "${raw.title.orEmpty()} ${raw.text.orEmpty()} ${raw.subText.orEmpty()}"
            .lowercase(Locale.ROOT)
        val hasGuidanceSignal = matchesCategory ||
            DISTANCE_REGEX.containsMatchIn(combined) ||
            combined.contains("turn ") ||
            combined.contains("head ") ||
            combined.contains("north") ||
            combined.contains("south") ||
            combined.contains("east") ||
            combined.contains("west") ||
            combined.contains("keep ") ||
            combined.contains("continue") ||
            combined.contains("straight") ||
            combined.contains("toward") ||
            combined.contains("exit") ||
            combined.contains("roundabout") ||
            combined.contains("arrive") ||
            combined.contains("min") ||
            combined.contains("eta")
        return hasGuidanceSignal
    }

    internal fun toPayload(raw: RawNavigationNotification): NavigationActivityPayload? {
        if (!isNavigationNotification(raw)) return null

        val cleanTitle = raw.title?.trim().orEmpty()
        val cleanText = raw.text?.trim().orEmpty()
        val cleanSub = raw.subText?.trim().orEmpty()
        val cleanInfo = raw.infoText?.trim().orEmpty()

        val distanceMatch = DISTANCE_REGEX.find(cleanTitle)
            ?: DISTANCE_REGEX.find(cleanText)
            ?: DISTANCE_REGEX.find(cleanSub)
            ?: DISTANCE_REGEX.find(cleanInfo)
        val distanceText = distanceMatch?.value.orEmpty()

        // Keep only the concise direction/maneuver (no repeated distance or road names)
        val rawStepSource = when {
            cleanText.isNotBlank() && !DISTANCE_REGEX.matches(cleanText) -> cleanText
            cleanTitle.isNotBlank() && !DISTANCE_REGEX.matches(cleanTitle) -> cleanTitle
            else -> cleanTitle.ifBlank { cleanText }
        }
        val strippedStep = rawStepSource
            .replace(DISTANCE_REGEX, "")
            .replace(ROAD_SUFFIX_REGEX, "")
            .trim(' ', '•', '·', '-', '|', ',')
            .ifBlank { "Navigating" }

        val combinedForManeuver = "$cleanTitle $cleanText".lowercase(Locale.ROOT)
        val maneuver = classifyManeuver(combinedForManeuver)

        val instruction = strippedStep

        val allSegments = listOf(cleanSub, cleanInfo, cleanText, cleanTitle)
        val etaSource = allSegments
            .firstOrNull { it.isNotBlank() && !it.equals(instruction, ignoreCase = true) && ETA_REGEX.containsMatchIn(it) }
            ?: allSegments.firstOrNull { it.isNotBlank() && !it.equals(instruction, ignoreCase = true) }
            .orEmpty()
        val etaText = if (etaSource.isNotBlank()) {
            ETA_REGEX.find(etaSource)?.value?.trim() ?: etaSource
        } else {
            ""
        }

        val combinedText = listOf(cleanTitle, cleanText, cleanSub, cleanInfo).joinToString(" · ")
        val extractedDestination = TOWARD_REGEX.find(combinedText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val fallbackSubDest = listOf(cleanSub, cleanInfo)
            .map { it.replace(ETA_REGEX, "").replace(DISTANCE_REGEX, "").trim(' ', '•', '·', '-', '|') }
            .firstOrNull { it.length >= 3 && !it.equals(KNOWN_NAV_PACKAGES[raw.packageName], ignoreCase = true) }
            .orEmpty()
        val destinationText = extractedDestination.ifBlank { fallbackSubDest }

        val progress = if (raw.progressMax > 0) {
            (raw.progress.toFloat() / raw.progressMax.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }

        val appName = KNOWN_NAV_PACKAGES[raw.packageName] ?: "Navigation"
        return NavigationActivityPayload(
            instruction = instruction,
            distanceText = distanceText,
            etaText = etaText,
            destinationText = destinationText,
            maneuver = maneuver,
            appName = appName,
            progressFraction = progress,
            notificationKey = raw.key
        )
    }

    fun classifyManeuver(lowercaseText: String): NavigationManeuver = when {
        lowercaseText.contains("arrive") || lowercaseText.contains("destination") ->
            NavigationManeuver.ARRIVED
        lowercaseText.contains("u-turn") || lowercaseText.contains("u turn") ->
            NavigationManeuver.UTURN
        lowercaseText.contains("roundabout") || lowercaseText.contains("traffic circle") ->
            NavigationManeuver.ROUNDABOUT
        lowercaseText.contains("slight left") || lowercaseText.contains("keep left") ->
            NavigationManeuver.SLIGHT_LEFT
        lowercaseText.contains("slight right") || lowercaseText.contains("keep right") ->
            NavigationManeuver.SLIGHT_RIGHT
        lowercaseText.contains("left") -> NavigationManeuver.LEFT
        lowercaseText.contains("right") -> NavigationManeuver.RIGHT
        else -> NavigationManeuver.STRAIGHT
    }
}
