package com.fangshen.manual.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangshen.manual.ui.theme.*
import ui.feice.mochi.basic.MochiButtonColors
import ui.feice.mochi.basic.MochiFloatingActionButton
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.*
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun MemoTitleBar(
    title: String,
    navigationIcon: @Composable () -> Unit,
    home: Boolean = false,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    if (!LocalClassic.current) {
        MochiTitleBar(title = title, navigationIcon = navigationIcon, actions = actions)
        return
    }
    val colors = MochiTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides if (home) Color.White else colors.onSurface) {
        Row(
            Modifier.fillMaxWidth().background(if (home) ClassicTopBar else colors.surface)
                .statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .heightIn(min = 64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigationIcon()
            Text(title, Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MochiTheme.textStyles.titleLarge, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            actions?.invoke(this)
        }
    }
}

@Composable
internal fun MemoBackButton(onClick: () -> Unit) {
    if (LocalClassic.current) {
        MemoIconButton(onClick) { MochiLucideIcon("arrow-left", contentDescription = "返回") }
    } else MochiBackButton(onClick = onClick)
}

@Composable
internal fun MemoTitleScaffold(
    title: String,
    navigationIcon: @Composable () -> Unit,
    scrollState: ScrollState,
    contentSpacing: Dp,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    when {
        LocalClassic.current -> MemoPage(topBar = { MemoTitleBar(title, navigationIcon) }) {
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(scrollState).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(contentSpacing), content = content)
        }
        compact -> MochiCompactTitleScaffold(title, navigationIcon = navigationIcon,
            scrollState = scrollState, contentSpacing = contentSpacing, content = content)
        else -> MochiLargeTitleScaffold(title, navigationIcon = navigationIcon,
            scrollState = scrollState, contentSpacing = contentSpacing, content = content)
    }
}

@Composable
internal fun MemoLazyTitleScaffold(
    title: String,
    navigationIcon: @Composable () -> Unit,
    contentSpacing: Dp,
    content: LazyListScope.() -> Unit,
) {
    if (LocalClassic.current) {
        MemoPage(topBar = { MemoTitleBar(title, navigationIcon) }) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(contentSpacing), content = content)
        }
    } else {
        MochiLazyLargeTitleScaffold(title, navigationIcon = navigationIcon,
            contentSpacing = contentSpacing, content = content)
    }
}

@Composable
internal fun MemoFloatingActionButton(
    onClick: () -> Unit,
    size: Dp,
    colors: MochiButtonColors,
    content: @Composable () -> Unit,
) {
    if (LocalClassic.current) {
        val shape = MochiTheme.shapes.large
        Box(Modifier.size(size).shadow(5.dp, shape).clip(shape).background(colors.container)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center) { content() }
    } else {
        MochiFloatingActionButton(onClick = onClick, size = size, colors = colors) { content() }
    }
}
