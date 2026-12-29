package com.fangshen.manual.ui.settings

import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.basic.MochiProgressRing
import com.fangshen.manual.ui.components.MemoIconButton
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.fangshen.manual.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AboutEasterEgg(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.aspectRatio(838f / 720f).clip(RoundedCornerShape(24.dp)).background(Color.White)) {
                if (Build.VERSION.SDK_INT >= 28) AnimatedEgg() else LegacyEgg()
                MemoIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                ) {
                    MochiLucideIcon("x", contentDescription = "关闭彩蛋", tint = Color.White)
                }
            }
        }
    }
}

@RequiresApi(28)
@Composable
private fun BoxScope.AnimatedEgg() {
    val resources = LocalContext.current.resources
    val animation by produceState<AnimatedImageDrawable?>(null, resources) {
        value = withContext(Dispatchers.IO) {
            val source = ImageDecoder.createSource(resources, R.raw.about_easter_egg)
            (ImageDecoder.decodeDrawable(source) as AnimatedImageDrawable).apply {
                repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            }
        }
    }
    val drawable = animation ?: return MochiProgressRing(null, Modifier.align(Alignment.Center))
    AndroidView(
        factory = { ImageView(it).apply { contentDescription = "彩蛋动画" } },
        modifier = Modifier.fillMaxSize(),
        update = { it.setImageDrawable(drawable) },
    )
    LifecycleResumeEffect(drawable) {
        drawable.start()
        onPauseOrDispose { drawable.stop() }
    }
}

// Android 7 和 8 使用系统旧版 GIF 解码器。
@Suppress("DEPRECATION")
@Composable
private fun BoxScope.LegacyEgg() {
    val resources = LocalContext.current.resources
    val loaded by produceState<android.graphics.Movie?>(null, resources) {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(R.raw.about_easter_egg).use { android.graphics.Movie.decodeStream(it) }
        }
    }
    val movie = loaded ?: return MochiProgressRing(null, Modifier.align(Alignment.Center))
    var playing by remember { mutableStateOf(false) }
    LifecycleResumeEffect(movie) {
        playing = true
        onPauseOrDispose { playing = false }
    }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(movie, playing) {
        if (!playing) return@LaunchedEffect
        val start = withFrameMillis { it } - frame
        val duration = movie.duration().coerceAtLeast(1)
        while (true) withFrameMillis { frame = ((it - start) % duration).toInt() }
    }
    Canvas(Modifier.fillMaxSize()) {
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.scale(size.width / movie.width(), size.height / movie.height())
        movie.setTime(frame)
        movie.draw(canvas, 0f, 0f)
        canvas.restore()
    }
}
