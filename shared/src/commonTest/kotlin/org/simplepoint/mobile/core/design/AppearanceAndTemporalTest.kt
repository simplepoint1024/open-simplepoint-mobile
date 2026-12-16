package org.simplepoint.mobile.core.design

import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.i18n.LocalizedText
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AppearanceAndTemporalTest {

    private val json = Json { encodeDefaults = true }

    @Test
    fun designSystemMatchesWebDualAppearancePalettesAndShapes() {
        val classicLight = SimplePointDesignSystem.colors(AppearancePreset.CLASSIC, ResolvedThemeMode.LIGHT)
        assertEquals(0xFF1677FF, classicLight.primary)
        assertEquals(0xFFF4F6F9, classicLight.workspace)

        val classicDark = SimplePointDesignSystem.colors(AppearancePreset.CLASSIC, ResolvedThemeMode.DARK)
        assertEquals(0xFF3B82F6, classicDark.primary)
        assertEquals(0xFF0B0F17, classicDark.workspace)

        val googleLight = SimplePointDesignSystem.colors(AppearancePreset.GOOGLE, ResolvedThemeMode.LIGHT)
        assertEquals(0xFF0B57D0, googleLight.primary)
        assertEquals(0xFFF0F4F9, googleLight.workspace)

        val googleDark = SimplePointDesignSystem.colors(AppearancePreset.GOOGLE, ResolvedThemeMode.DARK)
        assertEquals(0xFFA8C7FA, googleDark.primary)
        assertEquals(0xFF131314, googleDark.workspace)

        val classicShapes = SimplePointDesignSystem.shapes(AppearancePreset.CLASSIC)
        assertEquals(6, classicShapes.buttonRadiusDp)
        assertEquals(10, classicShapes.cardRadiusDp)

        val googleShapes = SimplePointDesignSystem.shapes(AppearancePreset.GOOGLE)
        assertEquals(100, googleShapes.buttonRadiusDp)
        assertEquals(16, googleShapes.cardRadiusDp)
        assertEquals(28, googleShapes.modalRadiusDp)
    }

    @Test
    fun appearancePreferenceWireFormatMatchesWebV1Contract() {
        val pref = AppearancePreference(
            preset = AppearancePreset.GOOGLE,
            mode = ThemeMode.DARK,
            size = AppearanceSize.LARGE
        )
        val encoded = json.encodeToString(AppearancePreference.serializer(), pref)
        assertEquals("""{"preset":"google","mode":"dark","size":"large"}""", encoded)
        val decoded = json.decodeFromString(AppearancePreference.serializer(), encoded)
        assertEquals(pref, decoded)
        assertEquals(ResolvedThemeMode.DARK, AppearancePreference(mode = ThemeMode.SYSTEM).resolveMode(true))
        assertEquals(ResolvedThemeMode.LIGHT, AppearancePreference(mode = ThemeMode.SYSTEM).resolveMode(false))
    }

    @Test
    fun unknownAndTerminalStatusesNeverDefaultToRunningTone() {
        val nonRunning = listOf("WITHDRAWN", "CANCELLED", "CANCELED", "OFFLINE", "RETIRED", "DRAFT", "UNKNOWN_X", "", null)
        nonRunning.forEach { status ->
            val tone = SimplePointDesignSystem.statusTone(status)
            assertNotEquals(SemanticStatusTone.PRIMARY, tone, "Status '$status' must never look running")
            assertEquals(SemanticStatusTone.DEFAULT, tone)
        }
        assertEquals(SemanticStatusTone.PRIMARY, SimplePointDesignSystem.statusTone("RUNNING"))
        assertEquals(SemanticStatusTone.SUCCESS, SimplePointDesignSystem.statusTone("COMPLETED"))
        assertEquals(SemanticStatusTone.DANGER, SimplePointDesignSystem.statusTone("REJECTED"))
        assertEquals(SemanticStatusTone.WARNING, SimplePointDesignSystem.statusTone("OVERDUE"))
    }

    @Test
    fun localizedTextAndMessageCatalogFollowBcp47FallbackWithoutEnglishRegex() {
        val text = LocalizedText(
            defaultValue = "采购申请",
            defaultLocale = "zh-CN",
            translations = mapOf(
                "zh-CN" to "采购申请单",
                "en-US" to "Purchase Request"
            )
        )
        assertEquals("采购申请单", text.resolve("zh-CN"))
        assertEquals("Purchase Request", text.resolve("en-US"))
        assertEquals("Purchase Request", text.resolve("en-GB"))
        assertEquals("采购申请单", text.resolve("fr-FR"))

        val catalog = MessageCatalog("zh-CN")
        assertEquals("数据已被他人修改，请刷新后重试", catalog.translate("error.conflict"))
        catalog.locale = "en-US"
        assertEquals("Data was modified concurrently. Please refresh and retry.", catalog.translate("error.conflict"))
        catalog.registerBundle("en-US", mapOf("custom.workflow.locked" to "Task is locked by another approver"))
        assertEquals("Task is locked by another approver", catalog.translate("custom.workflow.locked"))
    }

    @Test
    fun temporalFormatterPreservesDateAndTimeLiteralsAndConvertsOnlyInstants() {
        assertEquals("2026-04-15", TemporalFormatter.formatCalendarDate("2026-04-15"))
        assertEquals("2026-04-15", TemporalFormatter.formatCalendarDate("2026-04-15T00:00:00Z"))
        assertEquals("09:30:00", TemporalFormatter.formatCivilTime("09:30:00"))
        assertEquals("09:30", TemporalFormatter.formatCivilTime("09:30"))

        val shanghai = TimeZone.of("Asia/Shanghai")
        val utc = TimeZone.UTC
        assertEquals("2026-04-15 08:30", TemporalFormatter.formatInstant("2026-04-15T00:30:00Z", shanghai))
        assertEquals("2026-04-15 00:30:45", TemporalFormatter.formatInstant("2026-04-15T00:30:45Z", utc, includeSeconds = true))
    }
}
