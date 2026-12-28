package com.fangshen.manual.ui.home

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.ui.navigation.Routes

@Composable
internal fun SwipeRecord(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val requestDelete by rememberUpdatedState(onDelete)
    var distance by remember { mutableFloatStateOf(0f) }
    Box(
        modifier.padding(horizontal = 16.dp, vertical = 1.5.dp)
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                coroutineScope {
                    var returnJob: Job? = null
                    fun reset() {
                        returnJob = launch {
                            animate(distance, 0f, animationSpec = tween(160)) { value, _ ->
                                distance = value
                            }
                        }
                    }
                    detectHorizontalDragGestures(
                        onDragStart = {
                            returnJob?.cancel()
                            distance = 0f
                        },
                        onHorizontalDrag = { _, delta ->
                            distance = (distance - delta).coerceIn(0f, size.width.toFloat())
                        },
                        onDragEnd = {
                            // 只按松手时的实际位移判断，快速短滑不会触发确认。
                            if (size.width > 0 && distance >= size.width * 2f / 3f) requestDelete()
                            reset()
                        },
                        onDragCancel = { reset() },
                    )
                }
            },
    ) {
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = if (distance > 0f) 1f else 0f }
                .background(MaterialTheme.colorScheme.errorContainer).padding(end = 20.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
        }
        Box(Modifier.graphicsLayer { translationX = -distance }) { content() }
    }
}

@Composable
internal fun RecordMenu(
    entry: EntryEntity,
    group: List<EntryEntity>,
    canRepeat: Boolean,
    onNavigate: (String) -> Unit,
    onRepeat: () -> Unit,
    onDelete: (List<EntryEntity>) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.title) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatEventTime(entry.eventTime), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onNavigate(Routes.entryDetail(entry.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("查看详情")
                }
                TextButton(onClick = { onNavigate(Routes.entryEdit(entry.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (entry.type == "DOSE") "修改剂量、途径和时间" else "编辑记录")
                }
                if (canRepeat) {
                    TextButton(onClick = onRepeat, modifier = Modifier.fillMaxWidth()) { Text("再次记录 · 加入待服用") }
                }
                HorizontalDivider()
                TextButton(onClick = { onDelete(listOf(entry)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("删除此条记录", color = MaterialTheme.colorScheme.error)
                }
                if (group.size > 1) {
                    TextButton(onClick = { onDelete(group) }, modifier = Modifier.fillMaxWidth()) {
                        Text("撤销整组（${group.size} 条）", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
