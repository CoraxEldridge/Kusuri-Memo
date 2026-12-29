package com.fangshen.manual.ui.components

import com.fangshen.manual.model.VisualMode
import com.fangshen.manual.ui.theme.LocalVisualMode
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiFloatingActionButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiSwitch

@Composable
private fun memoBehavior() = when {
    mochiReduceMotion() -> MochiButtonDefaults.behavior(pressScale = 1f, follow = 0.dp, yieldToScroll = true)
    LocalVisualMode.current == VisualMode.EXPRESSIVE ->
        MochiButtonDefaults.behavior(pressScale = 1.12f, follow = 5.dp, yieldToScroll = true)
    else -> MochiButtonDefaults.behavior(pressScale = 1.06f, follow = 3.dp, yieldToScroll = true)
}

@Composable
internal fun MemoIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val foreground = LocalContentColor.current
    MochiIconButton(
        onClick = onClick,
        modifier = modifier,
        size = 48.dp,
        enabled = enabled,
        style = MochiButtonStyle.Text,
        behavior = memoBehavior(),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) foreground else foreground.copy(alpha = 0.38f),
            content = content,
        )
    }
}

@Composable
internal fun MemoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    style: MochiButtonStyle = if (primary) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MochiButtonDefaults.colors(style)
    MochiButton(onClick = onClick, modifier = modifier, enabled = enabled, style = style, colors = colors, behavior = memoBehavior()) {
        // Material 的文字和图标读取自己的前景色。
        CompositionLocalProvider(LocalContentColor provides if (enabled) colors.content else colors.disabledContent) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

@Composable
internal fun MemoDialog(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(decorFitsSystemWindows = false),
    ) {
        MochiSurface(
            modifier = Modifier.fillMaxWidth().safeDrawingPadding(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (title != null) ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

@Composable
internal fun MemoTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    MemoButton(onClick, modifier, enabled, style = MochiButtonStyle.Text, content = content)
}

@Composable
internal fun MemoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    colors: CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    content: @Composable ColumnScope.() -> Unit,
) {
    MochiSurface(
        modifier = modifier,
        onClick = onClick,
        color = colors.containerColor,
        contentColor = colors.contentColor,
        shape = shape,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
            Column(content = content)
        }
    }
}

@Composable
internal fun MemoFab(onClick: () -> Unit, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    MochiFloatingActionButton(
        size = 56.dp,
        onClick = onClick,
        colors = MochiButtonDefaults.colors().copy(
            container = scheme.primaryContainer,
            content = scheme.onPrimaryContainer,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onPrimaryContainer, content = content)
    }
}

@Composable
internal fun MemoSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    MochiSwitch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.semantics { contentDescription = label },
    )
}
