package org.simplepoint.mobile.core.design

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Account-synchronized appearance preference key shared with SimplePoint Web. */
const val APPEARANCE_PREFERENCE_KEY: String = "appearance.v1"

/** Dual visual presets aligned 1:1 with SimplePoint Dashboard Web (`classic` and `google` M3). */
@Serializable
enum class AppearancePreset {
    @SerialName("classic")
    CLASSIC,

    @SerialName("google")
    GOOGLE
}

@Serializable
enum class ThemeMode {
    @SerialName("light")
    LIGHT,

    @SerialName("dark")
    DARK,

    @SerialName("system")
    SYSTEM
}

enum class ResolvedThemeMode {
    LIGHT,
    DARK
}

@Serializable
enum class AppearanceSize {
    @SerialName("small")
    SMALL,

    @SerialName("middle")
    MIDDLE,

    @SerialName("large")
    LARGE
}

/** Wire-compatible with SimplePoint Web `appearance.v1` stored under `/common/users/preferences`. */
@Serializable
data class AppearancePreference(
    val preset: AppearancePreset = AppearancePreset.CLASSIC,
    val mode: ThemeMode = ThemeMode.LIGHT,
    val size: AppearanceSize = AppearanceSize.MIDDLE
) {
    fun resolveMode(systemInDarkTheme: Boolean): ResolvedThemeMode = when (mode) {
        ThemeMode.LIGHT -> ResolvedThemeMode.LIGHT
        ThemeMode.DARK -> ResolvedThemeMode.DARK
        ThemeMode.SYSTEM -> if (systemInDarkTheme) ResolvedThemeMode.DARK else ResolvedThemeMode.LIGHT
    }

    companion object {
        val DEFAULT: AppearancePreference = AppearancePreference()
    }
}

/** Semantic status tones aligned with platform status badges and analytics widgets. */
@Serializable
enum class SemanticStatusTone {
    DEFAULT,
    PRIMARY,
    SUCCESS,
    WARNING,
    DANGER,
    INFO
}

/** Platform ARGB color pair for semantic tags, pills, and alert banners. */
data class ToneColorPair(
    val foreground: Long,
    val container: Long,
    val border: Long
)

/**
 * Exact surface, primary, border, and semantic color tokens mirrored from
 * `open-simplepoint-dashboard/simplepoint-react/modules/simplepoint-host/src/appearance/palette.ts`.
 */
data class SimplePointColorTokens(
    val primary: Long,
    val onPrimary: Long,
    val primaryHover: Long,
    val primaryPressed: Long,
    val selected: Long,
    val onSelected: Long,
    val workspace: Long,
    val surface: Long,
    val surfaceContainer: Long,
    val surfaceContainerHigh: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
    val outlineVariant: Long,
    val error: Long,
    val onError: Long,
    val tones: Map<SemanticStatusTone, ToneColorPair>
)

/** Shape radii tokens aligned with `theme.ts` (`classic` vs `google` Material 3). */
data class SimplePointShapeTokens(
    val cardRadiusDp: Int,
    val inputRadiusDp: Int,
    val buttonRadiusDp: Int,
    val tagRadiusDp: Int,
    val modalRadiusDp: Int
)

object SimplePointDesignSystem {

    private val lightSemanticTones: Map<SemanticStatusTone, ToneColorPair> = mapOf(
        SemanticStatusTone.DEFAULT to ToneColorPair(0xFF475569, 0xFFF1F5F9, 0xFFCBD5E1),
        SemanticStatusTone.PRIMARY to ToneColorPair(0xFF1677FF, 0xFFEFF6FF, 0xFF93C5FD),
        SemanticStatusTone.SUCCESS to ToneColorPair(0xFF15803D, 0xFFF0FDF4, 0xFF86EFAC),
        SemanticStatusTone.WARNING to ToneColorPair(0xFFB45309, 0xFFFFFBEB, 0xFFFCD34D),
        SemanticStatusTone.DANGER to ToneColorPair(0xFFB91C1C, 0xFFFEF2F2, 0xFFFCA5A5),
        SemanticStatusTone.INFO to ToneColorPair(0xFF0369A1, 0xFFF0F9FF, 0xFF7DD3FC)
    )

    private val darkSemanticTones: Map<SemanticStatusTone, ToneColorPair> = mapOf(
        SemanticStatusTone.DEFAULT to ToneColorPair(0xFFCBD5E1, 0xFF1E293B, 0xFF334155),
        SemanticStatusTone.PRIMARY to ToneColorPair(0xFF93C5FD, 0xFF172554, 0xFF1D4ED8),
        SemanticStatusTone.SUCCESS to ToneColorPair(0xFF86EFAC, 0xFF052E16, 0xFF166534),
        SemanticStatusTone.WARNING to ToneColorPair(0xFFFDE68A, 0xFF451A03, 0xFFB45309),
        SemanticStatusTone.DANGER to ToneColorPair(0xFFFCA5A5, 0xFF450A0A, 0xFF991B1B),
        SemanticStatusTone.INFO to ToneColorPair(0xFF7DD3FC, 0xFF082F49, 0xFF0369A1)
    )

    private val classicLight = SimplePointColorTokens(
        primary = 0xFF1677FF,
        onPrimary = 0xFFFFFFFF,
        primaryHover = 0xFF4096FF,
        primaryPressed = 0xFF0958D9,
        selected = 0xFFEFF6FF,
        onSelected = 0xFF1677FF,
        workspace = 0xFFF4F6F9,
        surface = 0xFFFFFFFF,
        surfaceContainer = 0xFFF8FAFC,
        surfaceContainerHigh = 0xFFF1F5F9,
        onSurface = 0xFF0F172A,
        onSurfaceVariant = 0xFF475569,
        outline = 0xFFCBD5E1,
        outlineVariant = 0xFFE2E8F0,
        error = 0xFFDC2626,
        onError = 0xFFFFFFFF,
        tones = lightSemanticTones
    )

    private val classicDark = SimplePointColorTokens(
        primary = 0xFF3B82F6,
        onPrimary = 0xFFFFFFFF,
        primaryHover = 0xFF60A5FA,
        primaryPressed = 0xFF2563EB,
        selected = 0xFF172554,
        onSelected = 0xFF60A5FA,
        workspace = 0xFF0B0F17,
        surface = 0xFF111827,
        surfaceContainer = 0xFF162032,
        surfaceContainerHigh = 0xFF1E293B,
        onSurface = 0xFFF1F5F9,
        onSurfaceVariant = 0xFF94A3B8,
        outline = 0xFF334155,
        outlineVariant = 0xFF1E293B,
        error = 0xFFF87171,
        onError = 0xFF450A0A,
        tones = darkSemanticTones
    )

    private val googleLight = SimplePointColorTokens(
        primary = 0xFF0B57D0,
        onPrimary = 0xFFFFFFFF,
        primaryHover = 0xFF0842A0,
        primaryPressed = 0xFF062E6F,
        selected = 0xFFD3E3FD,
        onSelected = 0xFF041E49,
        workspace = 0xFFF0F4F9,
        surface = 0xFFFFFFFF,
        surfaceContainer = 0xFFE9EEF6,
        surfaceContainerHigh = 0xFFDDE3EA,
        onSurface = 0xFF1F1F1F,
        onSurfaceVariant = 0xFF444746,
        outline = 0xFF747775,
        outlineVariant = 0xFFE0E2E0,
        error = 0xFFB3261E,
        onError = 0xFFFFFFFF,
        tones = lightSemanticTones + mapOf(
            SemanticStatusTone.PRIMARY to ToneColorPair(0xFF0B57D0, 0xFFD3E3FD, 0xFFA8C7FA)
        )
    )

    private val googleDark = SimplePointColorTokens(
        primary = 0xFFA8C7FA,
        onPrimary = 0xFF062E6F,
        primaryHover = 0xFFBDD6FB,
        primaryPressed = 0xFF8AB4F8,
        selected = 0xFF004A77,
        onSelected = 0xFFC2E7FF,
        workspace = 0xFF131314,
        surface = 0xFF1B1B1F,
        surfaceContainer = 0xFF282A2C,
        surfaceContainerHigh = 0xFF333537,
        onSurface = 0xFFE3E3E3,
        onSurfaceVariant = 0xFFC4C7C5,
        outline = 0xFF8E918F,
        outlineVariant = 0xFF3C4043,
        error = 0xFFFFB4AB,
        onError = 0xFF690005,
        tones = darkSemanticTones + mapOf(
            SemanticStatusTone.PRIMARY to ToneColorPair(0xFFC2E7FF, 0xFF004A77, 0xFF0B57D0)
        )
    )

    fun colors(preset: AppearancePreset, mode: ResolvedThemeMode): SimplePointColorTokens =
        when (preset) {
            AppearancePreset.CLASSIC -> if (mode == ResolvedThemeMode.DARK) classicDark else classicLight
            AppearancePreset.GOOGLE -> if (mode == ResolvedThemeMode.DARK) googleDark else googleLight
        }

    fun shapes(preset: AppearancePreset): SimplePointShapeTokens =
        when (preset) {
            AppearancePreset.CLASSIC -> SimplePointShapeTokens(
                cardRadiusDp = 10,
                inputRadiusDp = 6,
                buttonRadiusDp = 6,
                tagRadiusDp = 6,
                modalRadiusDp = 12
            )
            AppearancePreset.GOOGLE -> SimplePointShapeTokens(
                cardRadiusDp = 16,
                inputRadiusDp = 8,
                buttonRadiusDp = 100,
                tagRadiusDp = 8,
                modalRadiusDp = 28
            )
        }

    /**
     * Maps domain status strings to platform semantic tones.
     * Per platform standards, unknown or terminal statuses NEVER default to a running appearance.
     */
    fun statusTone(rawStatus: String?): SemanticStatusTone =
        when (rawStatus?.trim()?.uppercase()) {
            "COMPLETED", "APPROVED", "DONE", "ACTIVE", "PUBLISHED", "SENT", "DELIVERED" ->
                SemanticStatusTone.SUCCESS
            "RUNNING", "IN_PROGRESS", "PENDING", "WAITING_ACTION" ->
                SemanticStatusTone.PRIMARY
            "HIGH", "URGENT", "RETRY", "WARNING", "OVERDUE" ->
                SemanticStatusTone.WARNING
            "REJECTED", "FAILED", "DEAD", "ERROR", "DANGER" ->
                SemanticStatusTone.DANGER
            "INFO" ->
                SemanticStatusTone.INFO
            "WITHDRAWN", "CANCELED", "CANCELLED", "OFFLINE", "RETIRED", "DRAFT", "TODO", null, "" ->
                SemanticStatusTone.DEFAULT
            else ->
                SemanticStatusTone.DEFAULT
        }
}
