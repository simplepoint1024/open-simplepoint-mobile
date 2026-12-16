package org.simplepoint.mobile.core.temporal

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Shared temporal presentation rules aligned with SimplePoint platform standards:
 * - Calendar DATE (`yyyy-MM-dd`) and civil TIME (`HH:mm[:ss]`) retain exact literal values without
 *   timezone conversion.
 * - Only offset-bearing instants (`DATETIME` / ISO-8601 Instant) are converted to viewer timezone.
 */
object TemporalFormatter {

    private val CALENDAR_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val CIVIL_TIME_REGEX = Regex("""^\d{2}:\d{2}(:\d{2})?$""")

    /** Renders a calendar date preserving its exact literal value without timezone shift. */
    fun formatCalendarDate(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return if (CALENDAR_DATE_REGEX.matches(trimmed)) trimmed else trimmed.substringBefore('T')
    }

    /** Renders a civil local time preserving its exact literal value without timezone shift. */
    fun formatCivilTime(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return if (CIVIL_TIME_REGEX.matches(trimmed)) trimmed else trimmed
    }

    /** Converts an offset-bearing ISO-8601 instant into the viewer's timezone (`yyyy-MM-dd HH:mm`). */
    fun formatInstant(
        isoInstant: String?,
        viewerTimeZone: TimeZone = TimeZone.currentSystemDefault(),
        includeSeconds: Boolean = false
    ): String {
        val trimmed = isoInstant?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val instant = runCatching { Instant.parse(trimmed) }.getOrNull() ?: return trimmed
        val dt = instant.toLocalDateTime(viewerTimeZone)
        val base = "${pad4(dt.year)}-${pad2(dt.monthNumber)}-${pad2(dt.dayOfMonth)} " +
            "${pad2(dt.hour)}:${pad2(dt.minute)}"
        return if (includeSeconds) "$base:${pad2(dt.second)}" else base
    }

    private fun pad2(v: Int): String = v.toString().padStart(2, '0')
    private fun pad4(v: Int): String = v.toString().padStart(4, '0')
}
