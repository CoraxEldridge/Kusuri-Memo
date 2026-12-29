package com.fangshen.manual.ui.home

import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.ui.navigation.Routes

@Composable
internal fun SwipeRecord(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val requestDelete by rememberUpdatedState(onDelete)
    val error = MochiTheme.colorScheme.error
    val foreground = MochiTheme.colorScheme.onError
    val actions = remember(error, foreground) {
        listOf(MochiSwipeAction(
            label = "删除",
            color = error,
            contentColor = foreground,
            onClick = { requestDelete() },
            // 确认前保留原行，取消时无需重建。
            removesRow = false,
            icon = { tint -> MochiLucideIcon("trash", contentDescription = null, tint = tint) },
        ))
    }
    MochiSwipeRow(
        actions = actions,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 1.5.dp).clip(RoundedCornerShape(16.dp)),
        fullSwipeFraction = 2f / 3f,
        background = MochiTheme.colorScheme.background,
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
    content: @Composable () -> Unit,
) {
    val actions = buildList {
        add(MochiItem("查看详情", onClick = { onNavigate(Routes.entryDetail(entry.id)) }))
        add(MochiItem(
            if (entry.type == "DOSE") "修改剂量、途径和时间" else "编辑记录",
            onClick = { onNavigate(Routes.entryEdit(entry.id)) },
        ))
        if (canRepeat) add(MochiItem("再次记录 · 加入待服用", onClick = onRepeat))
        add(MochiItem("删除此条记录", destructive = true, divider = true, onClick = { onDelete(listOf(entry)) }))
        if (group.size > 1) {
            add(MochiItem("撤销整组（${group.size} 条）", destructive = true, onClick = { onDelete(group) }))
        }
    }
    MochiContextMenu(items = actions, blurBackdrop = false, content = content)
}
