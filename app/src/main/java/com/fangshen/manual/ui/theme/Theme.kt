package com.fangshen.manual.ui.theme

import ui.feice.mochi.theme.MochiShapes
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.ProvideMochiIcons
import ui.feice.mochi.icons.MochiLucide
import com.fangshen.manual.model.VisualMode
import com.fangshen.manual.model.InterfaceStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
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

internal val LocalClassic = staticCompositionLocalOf { false }
internal val ClassicTopBar = Color(0xFF00695C)

private val ClassicShapes = MochiShapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

internal val ClassicLightColors by lazy {
    lightColorScheme(Color(0xFF6750A4)).copy(
        primary = Color(0xFF6750A4),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEADDFF),
        onPrimaryContainer = Color(0xFF21005D),
        secondary = Color(0xFF625B71),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE8DEF8),
        onSecondaryContainer = Color(0xFF1D192B),
        tertiary = Color(0xFF7D5260),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFD8E4),
        onTertiaryContainer = Color(0xFF31111D),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        background = Color(0xFFFEF7FF),
        onBackground = Color(0xFF1D1B20),
        surface = Color(0xFFFEF7FF),
        onSurface = Color(0xFF1D1B20),
        surfaceVariant = Color(0xFFE7E0EC),
        onSurfaceVariant = Color(0xFF49454F),
        outline = Color(0xFF79747E),
        outlineVariant = Color(0xFFCAC4D0),
        surfaceTint = Color(0xFF6750A4),
        inverseSurface = Color(0xFF322F35),
        inverseOnSurface = Color(0xFFF5EFF7),
        inversePrimary = Color(0xFFD0BCFF),
        surfaceContainerLow = Color(0xFFF7F2FA),
        surfaceContainer = Color(0xFFF3EDF7),
        surfaceContainerHigh = Color(0xFFECE6F0),
        surfaceContainerHighest = Color(0xFFE6E0E9),
    )
}
internal val ClassicDarkColors by lazy { darkColorScheme(Color(0xFF6750A4)) }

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
    style: InterfaceStyle = InterfaceStyle.IOS,
    content: @Composable () -> Unit,
) {
    val classic = style == InterfaceStyle.CLASSIC
    val dark = mode.isDark(isSystemInDarkTheme())
    val reduceMotion = mochiReduceMotion() || visuals == VisualMode.LIGHTWEIGHT
    CompositionLocalProvider(
        LocalDarkMode provides dark,
        LocalClassic provides classic,
        LocalVisualMode provides visuals,
        LocalMochiReduceMotion provides reduceMotion,
    ) {
        val glassSupported = MochiGraphics.shaders
        val look = remember(glassSupported, visuals, classic) {
            if (classic) MochiLooks.Mochi.customize {
                colors = MochiLookColors.custom(ClassicLightColors, ClassicDarkColors)
                glass = null
            } else MochiLooks.Ios.customize {
                colors = MemoColors
                if (!glassSupported || visuals == VisualMode.LIGHTWEIGHT) glass = null
                if (visuals == VisualMode.LIGHTWEIGHT) topBar = null
            }
        }
        MochiTheme(look = look, isDark = dark, shapes = if (classic) ClassicShapes else MemoShapes, systemBarAppearance = false) {
            ProvideMochiIcons(MochiLucide.Provider) {
                com.fangshen.manual.classic.theme.FangShenTheme(content)
            }
        }
    }
}
