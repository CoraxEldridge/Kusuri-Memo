package com.fangshen.manual.ui.home

import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import androidx.compose.runtime.*

@Composable
fun BottomModalPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    compact: Boolean = false,
    content: @Composable () -> Unit,
) {
    val state = rememberMochiSheetState(
        detents = if (compact) listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)
            else listOf(MochiSheetDetent.Large),
    )
    LaunchedEffect(visible) {
        if (visible) state.show() else if (state.isVisible) state.hide()
    }
    MochiSheet(
        state = state,
        hideNavigationBar = false,
        color = MochiTheme.colorScheme.surface,
        onDismiss = { if (visible) onDismiss() },
    ) { content() }
}
