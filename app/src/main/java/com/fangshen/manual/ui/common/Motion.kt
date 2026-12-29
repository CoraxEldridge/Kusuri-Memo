package com.fangshen.manual.ui.common

import com.fangshen.manual.ui.theme.LocalDarkMode
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.pressableCard(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.982f else 1f,
        animationSpec = tween(if (pressed) 70 else 135),
        label = "cardPress",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = interactions,
            indication = LocalIndication.current,
            onClick = onClick,
            onLongClick = onLongClick,
        )
}

@Composable
internal fun Modifier.acutePulse(enabled: Boolean): Modifier {
    if (!enabled) return this
    val opacity by rememberInfiniteTransition(label = "acuteEffect").animateFloat(
        initialValue = if (LocalDarkMode.current) 0.8f else 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "opacity",
    )
    return graphicsLayer { alpha = opacity }
}
