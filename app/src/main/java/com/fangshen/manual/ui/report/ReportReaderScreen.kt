package com.fangshen.manual.ui.report

import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoPage
import ui.feice.mochi.basic.MochiProgressRing
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.model.ReportCharacter
import com.fangshen.manual.ui.components.MemoDialog

@Composable
fun ReportReaderScreen(
    fileName: String,
    onBack: () -> Unit,
    viewModel: ReportReaderViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 当前展开备注的角色（报告者说明弹窗）
    var noteCharacter by remember { mutableStateOf<ReportCharacter?>(null) }

    MemoPage(
        containerColor = MochiTheme.colorScheme.background,
        topBar = {
            MemoTitleBar(
                title = (state as? ReaderState.Success)?.report?.head?.name?.ifEmpty { fileName }
                            ?: fileName,
                navigationIcon = { MemoBackButton(onClick = onBack) },
            )
        },
    ) { innerPadding ->
        when (val s = state) {
            ReaderState.Loading -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            ) { MochiProgressRing(null) }

            is ReaderState.Error -> Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(s.message, color = MochiTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                Text(
                    "请在列表长按该报告选择编辑，修正格式后再阅读。",
                    style = MochiTheme.textStyles.bodySmall,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }

            is ReaderState.Success -> ReportBody(
                report = s.report,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                onCharacterClick = { noteCharacter = it },
            )
        }
    }

    noteCharacter?.let { c ->
        MemoDialog(
            onDismissRequest = { noteCharacter = null },
            title = c.name,
            text = { Text(c.note.orEmpty()) },
            actions = listOf(
                MochiDialogAction("知道了", MochiDialogActionRole.Primary, onClick = { noteCharacter = null }),
            ),
        )
    }
}
