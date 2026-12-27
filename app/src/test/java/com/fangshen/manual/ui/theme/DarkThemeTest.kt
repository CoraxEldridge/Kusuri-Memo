package com.fangshen.manual.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.fangshen.manual.data.JsonData
import com.fangshen.manual.data.JsonDataStore
import com.fangshen.manual.data.decodeImportJson
import com.fangshen.manual.model.AppSettings
import com.fangshen.manual.model.EffectSeverity
import com.fangshen.manual.model.ThemeMode
import com.fangshen.manual.model.parseSettings
import com.fangshen.manual.ui.common.darkEffectColors
import com.fangshen.manual.ui.home.darkCurveInks
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DarkThemeTest {
    @get:Rule val temp = TemporaryFolder()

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

    private fun assertGray(color: Color) {
        assertEquals(color.toString(), color.red, color.green, 0f)
        assertEquals(color.toString(), color.green, color.blue, 0f)
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    @Test fun materialPaletteIsNeutralIncludingErrorsAndInverseColors() = with(DarkColors) {
        listOf(
            primary, onPrimary, primaryContainer, onPrimaryContainer, inversePrimary,
            secondary, onSecondary, secondaryContainer, onSecondaryContainer,
            tertiary, onTertiary, tertiaryContainer, onTertiaryContainer,
            background, onBackground, surface, onSurface, surfaceVariant, onSurfaceVariant,
            surfaceTint, inverseSurface, inverseOnSurface, error, onError, errorContainer,
            onErrorContainer, outline, outlineVariant, scrim, surfaceBright, surfaceDim,
            surfaceContainerLowest, surfaceContainerLow, surfaceContainer,
            surfaceContainerHigh, surfaceContainerHighest,
        ).forEach(::assertGray)
        assertTrue(background.luminance() < 0.01f)
        assertNotEquals(LightColors.primary.red, LightColors.primary.blue)
    }

    @Test fun textAndEffectLabelsHaveReadableContrast() = with(DarkColors) {
        val pairs = listOf(
            primary to onPrimary, secondary to onSecondary, tertiary to onTertiary,
            primaryContainer to onPrimaryContainer, secondaryContainer to onSecondaryContainer,
            tertiaryContainer to onTertiaryContainer, surface to onSurface, surfaceVariant to onSurfaceVariant,
            surfaceContainerHighest to onSurfaceVariant, background to onBackground,
            error to onError, errorContainer to onErrorContainer, inverseSurface to inverseOnSurface,
        ) + EffectSeverity.entries.map(::darkEffectColors)
        pairs.forEach { (bg, fg) ->
            assertGray(bg)
            assertGray(fg)
            assertTrue("Low contrast $bg / $fg", contrast(bg, fg) >= 4.5f)
        }
    }

    @Test fun curvesUseDifferentLinePatternsAndRemainVisible() {
        assertTrue(darkCurveInks.any { it.dash == 0 })
        assertTrue(darkCurveInks.any { it.dash > 0 })
        assertEquals(darkCurveInks.size, darkCurveInks.distinct().size)
        darkCurveInks.forEach {
            assertGray(it.color)
            assertTrue(contrast(DarkColors.surfaceContainerLow, it.color) >= 3f)
        }
    }
}
