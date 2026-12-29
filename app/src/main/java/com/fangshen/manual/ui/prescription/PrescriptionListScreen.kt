package com.fangshen.manual.ui.prescription

import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import com.fangshen.manual.ui.components.ConfirmDialog
import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoDialog
import com.fangshen.manual.ui.components.MemoFab
import com.fangshen.manual.ui.components.MemoTextButton
import com.fangshen.manual.util.LongCapture
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrescriptionListScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: PrescriptionListViewModel,
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var actionTarget by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val captureScope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val feedback = com.fangshen.manual.ui.common.rememberLedgerFeedback(snackbar)
    PrescriptionRepeatDialog(viewModel, feedback)

    // 从编辑页返回时刷新
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("处方", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    MemoIconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        floatingActionButton = {
            MemoFab(
                onClick = { showCreate = true },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "添加新的处方")
            }
        },
    ) { innerPadding ->
        if (items.isEmpty() && !loading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Text(
                    text = "还没有处方。点右下角 + 创建您的药物组合。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (items.isNotEmpty()) {
                item(key = "prescription_list_hint") {
                    Text(
                        text = "点击处方即可按所列剂量记入当前时间；长按可编辑、分享或删除。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 2.dp),
                    )
                }
            }
            items(items = items, key = { it.displayName }) { summary ->
                PrescriptionCard(
                    modifier = (if (mochiReduceMotion()) Modifier else Modifier.animateItem(placementSpec = androidx.compose.animation.core.tween(180))),
                    summary = summary,
                    onClick = {
                        viewModel.addToDoseRecords(summary.displayName, onResult = feedback)
                    },
                    onPin = { viewModel.togglePin(summary.displayName) },
                    onLongClick = { actionTarget = summary.displayName },
                )
            }
        }
    }

    if (showCreate) {
        CreatePrescriptionDialog(
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                viewModel.create(name) { displayName -> onEdit(displayName) }
            },
        )
    }

    pendingDelete?.let { name ->
        ConfirmDialog(
            title = "删除处方",
            message = "确认删除「${name}」吗？",
            confirmText = "删除",
            destructive = true,
            onConfirm = { viewModel.delete(name) },
            onDismiss = { pendingDelete = null },
        )
    }
    actionTarget?.let { name ->
        PrescriptionActionDialog(
            onEdit = { actionTarget = null; onEdit(name) },
            onScreenshot = {
                actionTarget = null
                captureScope.launch {
                    val shot = viewModel.renderForScreenshot(name) ?: return@launch
                    LongCapture.capture(context, "处方_" + shot.name.ifEmpty { name }) {
                        PrescriptionForCapture(shot)
                    }
                }
            },
            onDelete = { actionTarget = null; pendingDelete = name },
            onShare = { actionTarget = null; viewModel.share(name) },
            onDismiss = { actionTarget = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PrescriptionCard(
    modifier: Modifier,
    summary: PrescriptionSummary,
    onPin: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    MemoCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = "按处方加入服药记录",
                onLongClickLabel = "打开处方操作",
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PrescriptionHeading(summary, onPin)
            summary.rows.forEach { row -> RxDrugRow(row) }
            RxEffectFlow(summary.effects)
        }
    }
}

@Composable
private fun CreatePrescriptionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    MemoDialog(
        onDismissRequest = onDismiss,
        title = "新建处方",
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("处方名称") },
                singleLine = true,
                supportingText = { Text("例如：加州火箭燃料、氟奥合剂") },
            )
        },
        actions = listOf(
            MochiDialogAction(
                "创建并编辑", MochiDialogActionRole.Primary,
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ),
            MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = onDismiss),
        ),
    )
}

@Composable
private fun PrescriptionActionDialog(
    onEdit: () -> Unit,
    onScreenshot: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    MemoDialog(
        onDismissRequest = onDismiss,
        title = "处方操作",
        text = {
            Column {
                MemoTextButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                    Text("编辑", textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                }
                MemoTextButton(onClick = onScreenshot, modifier = Modifier.fillMaxWidth()) {
                    Text("截图保存到相册", textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                }
                MemoTextButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Text("分享", textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                }
                MemoTextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        actions = listOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = onDismiss),
        ),
    )
}
