package com.fangshen.manual.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.ui.navigation.Routes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeRecord(
    onDelete: (restore: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // 滑动状态仅属于这次手势，撤销或重建列表时不要恢复已滑出的状态。
    val swipe = remember(density) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            density = density,
            positionalThreshold = { it * 0.5f },
        )
    }
    LaunchedEffect(swipe, swipe.currentValue) {
        if (swipe.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete { scope.launch { swipe.reset() } }
        }
    }
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        gesturesEnabled = swipe.currentValue == SwipeToDismissBoxValue.Settled,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 2.dp)
                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp))
                        .padding(end = 20.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "删除记录", tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        },
    ) { content() }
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
