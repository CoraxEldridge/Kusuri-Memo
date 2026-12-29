package com.fangshen.manual.ui.theme

import ui.feice.mochi.theme.MochiShapes
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.ProvideMochiIcons
import ui.feice.mochi.icons.MochiLucide
import com.fangshen.manual.model.VisualMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.fangshen.manual.model.ThemeMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import ui.feice.mochi.ios.Ios
import ui.feice.mochi.ios.IosPalette
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiTheme

internal val LocalVisualMode = staticCompositionLocalOf { VisualMode.BALANCED }
internal val LocalDarkMode = staticCompositionLocalOf { false }

internal fun iosDarkDrugColor(color: Color): Color = when {
    color == Color.Black -> IosPalette.Dark.gray
    color.luminance() < 0.18f -> lerp(color, Color.White, 0.46f)
    else -> color
}

@Composable
internal fun drugMarkerColor(original: Color): Color =
    if (LocalDarkMode.current) iosDarkDrugColor(original) else original

private val IosLightScheme = iosColorScheme(isDark = false)

// 分组卡片与页面背景分层，保留 iOS 控件和玻璃材质的专用调色板。
internal val MemoLightColors = with(IosLightScheme) {
    copy(
        primaryContainer = Color(0xFFDDEEFF),
        onPrimaryContainer = Color(0xFF003A70),
        onSurfaceVariant = Color(0xFF63636B),
        secondary = Color(0xFF515159),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE5E5EA),
        onSecondaryContainer = onSurface,
        tertiaryContainer = Color(0xFFE8E7FC),
        onTertiaryContainer = onSurface,
        surfaceTint = Color.Transparent,
        errorContainer = Color(0xFFFFE4E3),
        onErrorContainer = Color(0xFF821613),
        outline = Color(0xFF777780),
        outlineVariant = outline,
        surfaceContainerLow = Color(0xFFF6F6FA),
        surfaceVariant = Color(0xFFECECF1),
    )
}

internal val MemoDarkColors = with(iosColorScheme(isDark = true)) {
    copy(
        onPrimary = background,
        primaryContainer = lerp(surfaceContainer, primary, 0.28f),
        onPrimaryContainer = lerp(primary, Color.White, 0.55f),
        onSecondary = background,
        secondaryContainer = surfaceContainerHigh,
        onSecondaryContainer = onSurface,
        onTertiary = background,
        tertiaryContainer = lerp(surfaceContainer, tertiary, 0.27f),
        onTertiaryContainer = lerp(tertiary, Color.White, 0.57f),
        surface = surfaceContainer,
        surfaceVariant = Color(0xFF242426),
        surfaceTint = Color.Transparent,
        onError = background,
        errorContainer = lerp(surfaceContainer, error, 0.22f),
        onErrorContainer = lerp(error, Color.White, 0.55f),
        outline = IosPalette.Dark.gray,
        outlineVariant = outline,
    )
}

private val MemoShapes = MochiShapes(
    extraSmall = MochiRoundedRectangle(6.dp),
    small = MochiRoundedRectangle(10.dp),
    medium = MochiRoundedRectangle(14.dp),
    large = MochiRoundedRectangle(20.dp),
    extraLarge = MochiRoundedRectangle(28.dp),
)

private object MemoColors : MochiLookColors by MochiLooks.Ios.colors {
    @Composable
    override fun colorScheme(isDark: Boolean, pureBlackDark: Boolean?) =
        if (isDark) MemoDarkColors else MemoLightColors
}

@Composable
fun FangShenTheme(
    mode: ThemeMode,
    visuals: VisualMode = VisualMode.BALANCED,
    content: @Composable () -> Unit,
) {
    val dark = mode.isDark(isSystemInDarkTheme())
    val reduceMotion = mochiReduceMotion() || visuals == VisualMode.LIGHTWEIGHT
    CompositionLocalProvider(
        LocalDarkMode provides dark,
        LocalVisualMode provides visuals,
        LocalMochiReduceMotion provides reduceMotion,
    ) {
        val glassSupported = MochiGraphics.shaders
        val look = remember(glassSupported, visuals) {
            MochiLooks.Ios.customize {
                colors = MemoColors
                if (!glassSupported || visuals == VisualMode.LIGHTWEIGHT) glass = null
                if (visuals == VisualMode.LIGHTWEIGHT) topBar = null
            }
        }
        MochiTheme(look = look, isDark = dark, shapes = MemoShapes, systemBarAppearance = false) {
            ProvideMochiIcons(MochiLucide.Provider, content)
        }
    }
}
