package com.fangshen.manual.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun LeftModalDrawer(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) = SlidingPanel(visible, onDismiss, Orientation.Horizontal, Modifier, content)

// 在当前窗口内绘制，遮罩可延伸到导航栏下方。
@Composable
fun BottomModalPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = SlidingPanel(visible, onDismiss, Orientation.Vertical, modifier, content)

internal fun panelOffset(current: Float, delta: Float, extent: Int): Float =
    if (extent <= 0) current else (current + delta / extent).coerceIn(0f, 1f)

internal fun shouldClosePanel(fraction: Float, velocityDp: Float): Boolean = when {
    velocityDp <= -800f -> false
    velocityDp >= 800f -> fraction > 0f
    else -> fraction >= 0.32f
}

@Composable
private fun SlidingPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    orientation: Orientation,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    var mounted by remember { mutableStateOf(false) }
    if (!visible && !mounted) return

    val vertical = orientation == Orientation.Vertical
    val direction = if (vertical) 1f else -1f
    val density = LocalDensity.current.density
    val dismiss by rememberUpdatedState(onDismiss)
    var extent by remember { mutableIntStateOf(0) }
    var hidden by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var release by remember { mutableIntStateOf(0) }
    val drag = rememberDraggableState { delta ->
        hidden = panelOffset(hidden, direction * delta, extent)
    }

    // 拖动与过渡共用同一个位移。动画中再次按住时从屏幕上的位置继续。
    LaunchedEffect(visible, dragging, release) {
        mounted = true
        if (visible && dragging) return@LaunchedEffect
        val target = if (visible) 0f else 1f
        if (hidden != target) {
            animate(
                initialValue = hidden,
                targetValue = target,
                animationSpec = tween(if (visible) 220 else 165, easing = LinearOutSlowInEasing),
            ) { value, _ -> if (!dragging || !visible) hidden = value }
        }
        if (!visible) mounted = false
    }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = (1f - hidden) * 0.32f) }
                .pointerInput(visible) { detectTapGestures { if (visible) dismiss() } },
        )
        Box(
            Modifier.align(if (vertical) Alignment.BottomCenter else Alignment.CenterStart)
                .onSizeChanged { extent = if (vertical) it.height else it.width }
                .graphicsLayer {
                    if (vertical) translationY = size.height * hidden
                    else translationX = -size.width * hidden
                }
                .draggable(
                    state = drag,
                    orientation = orientation,
                    enabled = visible,
                    onDragStarted = { dragging = true },
                    onDragStopped = { velocity ->
                        dragging = false
                        release++
                        if (visible && shouldClosePanel(hidden, direction * velocity / density)) dismiss()
                    },
                ),
        ) {
            content()
            if (vertical) {
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(32.dp, 4.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), CircleShape),
                )
            }
            // 退场时拦住连续点按，避免再次添加或点到下层页面。
            if (!visible) Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
        }
    }
}
