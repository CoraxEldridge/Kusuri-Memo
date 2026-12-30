package com.fangshen.manual.ui.theme

import com.fangshen.manual.model.VisualMode
import com.fangshen.manual.model.InterfaceStyle
import com.fangshen.manual.model.ButtonFinish
import com.fangshen.manual.model.toJson
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.fangshen.manual.data.JsonData
import com.fangshen.manual.data.JsonDataStore
import com.fangshen.manual.data.decodeImportJson
import com.fangshen.manual.model.AppSettings
import com.fangshen.manual.model.EffectSeverity
import com.fangshen.manual.model.EffectValence
import com.fangshen.manual.model.SubjectiveTagColors
import com.fangshen.manual.model.ThemeMode
import com.fangshen.manual.model.parseSettings
import com.fangshen.manual.ui.common.iosDarkEffectColors
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ui.feice.mochi.ios.IosPalette

class DarkThemeTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun classicStyleRoundTripsAndRestoresButtonChoice() {
        val classic = AppSettings(interfaceStyle = InterfaceStyle.CLASSIC, buttonFinish = ButtonFinish.GLASS)
        val store = JsonDataStore(temp.root)
        store.importData(JsonData(settings = classic))
        assertEquals(classic, JsonDataStore(temp.root).snapshot().settings)
        assertEquals(classic, decodeImportJson(store.exportJsonString()).settings)
        assertEquals(ButtonFinish.SOLID, classic.effectiveFinish(true))
        assertEquals(ButtonFinish.GLASS, classic.copy(interfaceStyle = InterfaceStyle.IOS).effectiveFinish(true))
        for (data in listOf(JSONObject(), JSONObject().put("interfaceStyle", "unknown"))) {
            assertEquals(InterfaceStyle.IOS, parseSettings(data).interfaceStyle)
        }
    }

    @Test fun classicColorsKeepReadableLabels() {
        assertTrue(contrast(ClassicTopBar, Color.White) >= 4.5f)
        for (scheme in listOf(ClassicLightColors, ClassicDarkColors)) {
            assertTrue(contrast(scheme.background, scheme.onBackground) >= 4.5f)
            assertTrue(contrast(scheme.primaryContainer, scheme.onPrimaryContainer) >= 4.5f)
        }
    }

    @Test fun oldAppearanceIsIgnoredWithoutChangingOtherPreferences() {
        val settings = AppSettings(
            themeMode = ThemeMode.DARK,
            visualMode = VisualMode.LIGHTWEIGHT,
            buttonFinish = ButtonFinish.GLASS,
        )
        for (old in listOf("STANDARD", "IOS", "future")) {
            val restored = parseSettings(settings.toJson().put("appearance", old))
            assertEquals(settings, restored)
            assertFalse(restored.toJson().has("appearance"))
        }
    }

    @Test fun visualModesPreservePreferencesThroughRestartAndBackup() {
        val store = JsonDataStore(temp.root)
        for (mode in VisualMode.entries) {
            val settings = AppSettings(visualMode = mode, buttonFinish = ButtonFinish.GLASS)
            store.importData(JsonData(settings = settings))
            assertEquals(settings, JsonDataStore(temp.root).snapshot().settings)
            assertEquals(settings, decodeImportJson(store.exportJsonString()).settings)
            assertEquals(ButtonFinish.SOLID, settings.effectiveFinish(false))
            assertFalse(settings.animateChart(true))
            assertFalse(settings.copy(chartAnimation = false).animateChart(false))
            assertEquals(mode != VisualMode.LIGHTWEIGHT, settings.animateChart(false))
            assertEquals(mode != VisualMode.LIGHTWEIGHT, settings.effectiveFinish(true) == ButtonFinish.GLASS)
        }
    }

    @Test fun explicitChoiceOverridesSystemAndOldSettingsFollowSystem() {
        for (system in listOf(true, false)) {
            assertEquals(system, ThemeMode.SYSTEM.isDark(system))
            assertFalse(ThemeMode.LIGHT.isDark(system))
            assertTrue(ThemeMode.DARK.isDark(system))
        }
        assertEquals(ThemeMode.SYSTEM, parseSettings(JSONObject()).themeMode)
        assertEquals(ThemeMode.SYSTEM, parseSettings(JSONObject().put("themeMode", "future")).themeMode)
    }

    @Test fun allChoicesSurviveRestartAndBackup() {
        val store = JsonDataStore(temp.root)
        for (mode in ThemeMode.entries) {
            store.importData(JsonData(settings = AppSettings(themeMode = mode)))
            assertEquals(mode, JsonDataStore(temp.root).snapshot().settings.themeMode)
            assertEquals(mode, decodeImportJson(store.exportJsonString()).settings.themeMode)
        }
    }

    @Test fun buttonFinishSurvivesSettingsRoundTripAndDefaultsToSolid() {
        assertEquals(ButtonFinish.SOLID, parseSettings(JSONObject()).buttonFinish)
        assertEquals(ButtonFinish.SOLID, parseSettings(JSONObject().put("buttonFinish", "future")).buttonFinish)
        for (finish in ButtonFinish.entries) {
            val settings = AppSettings(buttonFinish = finish, themeMode = ThemeMode.DARK)
            assertEquals(settings, parseSettings(settings.toJson()))
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    @Test fun iosDarkThemeUsesAnIosAccentOnDarkSurfaces() = with(MemoDarkColors) {
        assertEquals(Color.Black, background)
        assertEquals(IosPalette.Dark.blue, primary)
        assertTrue(surfaceContainer.luminance() > background.luminance())
        assertTrue(contrast(primary, onPrimary) >= 4.5f)
        assertTrue(contrast(surfaceContainerHighest, onSurfaceVariant.compositeOver(surfaceContainerHighest)) >= 4.5f)
        SubjectiveTagColors.BUILT_IN_ORDER.plus("自定义标签").forEach { tag ->
            val color = iosDarkDrugColor(Color(SubjectiveTagColors.colorOf(tag)))
            assertTrue("Low contrast marker: $tag", contrast(surfaceContainerLow, color) >= 3f)
        }
    }

    @Test fun iosDarkEffectLabelsKeepTheirColorAndContrast() {
        EffectSeverity.entries.forEach { severity ->
            EffectValence.entries.plus(null).forEach { valence ->
                listOf(false, true).forEach { isPack ->
                    val (bg, fg) = iosDarkEffectColors(severity, valence, isPack)
                    assertTrue("Low contrast $severity / $valence / pack=$isPack", contrast(bg, fg) >= 4.5f)
                }
            }
        }
        assertNotEquals(
            iosDarkEffectColors(EffectSeverity.MODERATE, EffectValence.POSITIVE, false).first,
            iosDarkEffectColors(EffectSeverity.MODERATE, EffectValence.NEGATIVE, false).first,
        )
    }

    @Test fun groupedCardsAndLabelsStayDistinct() {
        assertNotEquals(MemoLightColors.surfaceContainer, MemoLightColors.surfaceContainerLowest)
        assertNotEquals(MemoDarkColors.background, MemoDarkColors.surfaceContainer)
        for (scheme in listOf(MemoLightColors, MemoDarkColors)) {
            val card = if (scheme.isDark) scheme.surfaceContainer else scheme.surfaceContainerLowest
            assertNotEquals(scheme.surfaceVariant, card)
            assertTrue(contrast(card, scheme.onSurfaceVariant.compositeOver(card)) >= 4.5f)
        }
    }

    @Test fun lightAndDarkSurfacesKeepReadableText() {
        for (scheme in listOf(MemoLightColors, MemoDarkColors)) {
            with(scheme) {
                assertTrue(contrast(background, onBackground.compositeOver(background)) >= 4.5f)
                assertTrue(contrast(surface, onSurface.compositeOver(surface)) >= 4.5f)
                assertTrue(contrast(surfaceContainer, onSurface.compositeOver(surfaceContainer)) >= 4.5f)
            }
        }
    }
}
