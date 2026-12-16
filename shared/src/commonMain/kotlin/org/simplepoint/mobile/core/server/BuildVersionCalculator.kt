package org.simplepoint.mobile.core.server

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Shared time-based build number calculator matching both Android ({@code versionCode}) and
 * iOS ({@code CFBundleVersion}) packaging scripts.
 *
 * <p>Formula (UTC): {@code ((year - 2020) * 100_000_000) + (month * 1_000_000) + (day * 10_000) +
 * (hour * 100) + minute}. Strictly monotonic per minute and safely fits inside Android's 32-bit
 * signed integer {@code versionCode} ceiling ({@code <= 2_100_000_000}) through year 2040.
 */
object BuildVersionCalculator {

    private const val BASE_YEAR = 2020
    const val ANDROID_MAX_VERSION_CODE: Long = 2_100_000_000L

    fun computeUtcBuildNumber(instant: Instant): Long {
        val dt = instant.toLocalDateTime(TimeZone.UTC)
        val yearOffset = (dt.year - BASE_YEAR).coerceAtLeast(1).toLong()
        return (yearOffset * 100_000_000L) +
            (dt.monthNumber * 1_000_000L) +
            (dt.dayOfMonth * 10_000L) +
            (dt.hour * 100L) +
            dt.minute.toLong()
    }

    /** Formats a user-facing version label combining marketing version and numeric build number. */
    fun formatDisplayVersion(versionName: String, buildNumber: Long): String {
        val cleanVer = versionName.trim().ifEmpty { "0.0.0" }
        return if (buildNumber > 0L) "v$cleanVer ($buildNumber)" else "v$cleanVer"
    }
}
