package com.fangshen.manual.ui.home

import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoDialog
import com.fangshen.manual.ui.navigation.Routes

@Composable
internal fun SwipeRecord(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val requestDelete by rememberUpdatedState(onDelete)
    val error = MaterialTheme.colorScheme.error
    val foreground = MaterialTheme.colorScheme.onError
    val actions = remember(error, foreground) {
        listOf(MochiSwipeAction(
            label = "删除",
            color = error,
            contentColor = foreground,
            onClick = { requestDelete() },
            // 确认前保留原行，取消时无需重建。
            removesRow = false,
            icon = { tint -> Icon(Icons.Rounded.Delete, contentDescription = null, tint = tint) },
        ))
    }
    MochiSwipeRow(
        actions = actions,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 1.5.dp).clip(RoundedCornerShape(16.dp)),
        fullSwipeFraction = 2f / 3f,
        background = MaterialTheme.colorScheme.background,
        content = content,
    )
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
    MemoDialog(
        onDismissRequest = onDismiss,
        title = entry.title,
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatEventTime(entry.eventTime), style = MaterialTheme.typography.bodySmall)
                MemoButton(onClick = { onNavigate(Routes.entryDetail(entry.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("查看详情")
                }
                MemoButton(onClick = { onNavigate(Routes.entryEdit(entry.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (entry.type == "DOSE") "修改剂量、途径和时间" else "编辑记录")
                }
                if (canRepeat) {
                    MemoButton(onClick = onRepeat, modifier = Modifier.fillMaxWidth()) { Text("再次记录 · 加入待服用") }
                }
                HorizontalDivider()
                MemoButton(onClick = { onDelete(listOf(entry)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("删除此条记录", color = MaterialTheme.colorScheme.error)
                }
                if (group.size > 1) {
                    MemoButton(onClick = { onDelete(group) }, modifier = Modifier.fillMaxWidth()) {
                        Text("撤销整组（${group.size} 条）", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        actions = listOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = onDismiss),
        ),
    )
}
