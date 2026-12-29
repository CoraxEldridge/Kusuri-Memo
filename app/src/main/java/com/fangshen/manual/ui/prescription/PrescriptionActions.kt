package com.fangshen.manual.ui.prescription

import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.LedgerResult
import com.fangshen.manual.ui.components.ConfirmDialog

@Composable
internal fun PrescriptionHeading(item: PrescriptionSummary, onPin: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            RxTitle(item.name.ifBlank { item.displayName })
            item.lastUsed?.let {
                Text("上次记录  ${formatEventTime(it)}", style = MochiTheme.textStyles.bodySmall,
                    color = MochiTheme.colorScheme.onSurfaceVariant)
            }
        }
        MemoIconButton(onClick = { onPin() }, modifier = Modifier.semantics { selected = item.pinned }) {
            MochiLucideIcon(
                "pin",
                style = if (item.pinned) MochiIconStyle.Filled else MochiIconStyle.Outline,
                contentDescription = if (item.pinned) "取消置顶" else "置顶处方",
            )
        }
    }
}

@Composable
internal fun PrescriptionRepeatDialog(viewModel: PrescriptionListViewModel, feedback: (LedgerResult) -> Unit) {
    val request by viewModel.repeatRequest.collectAsStateWithLifecycle()
    val repeat = request ?: return
    ConfirmDialog(
        title = "确认再次记录？",
        message = "处方「${repeat.displayName}」已于 ${formatEventTime(repeat.previous.recordedAt)} 记录，距今不足 5 分钟。请核对是否需要再记一组。",
        confirmText = "再次记录",
        onConfirm = {
            viewModel.repeatRequest.value = null
            viewModel.addToDoseRecords(repeat.displayName, repeat.previous.previousBatch, feedback)
        },
        onDismiss = { viewModel.repeatRequest.value = null },
    )
}
