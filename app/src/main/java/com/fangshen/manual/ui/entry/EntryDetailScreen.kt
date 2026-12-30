package com.fangshen.manual.ui.entry

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoPage
import ui.feice.mochi.basic.MochiPopoverBox
import com.fangshen.manual.ui.components.MemoTextButton
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.core.formatDuration
import com.fangshen.manual.core.formatFullDateTime
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.EntryType
import com.fangshen.manual.model.Route
import com.fangshen.manual.ui.components.ConfirmDialog
import com.fangshen.manual.ui.components.EmptyState
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoTextButton
import com.fangshen.manual.ui.navigation.Routes

@Composable
fun EntryDetailScreen(
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: EntryDetailViewModel,
) {
    val entry by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDelete by remember { mutableStateOf(false) }

    MemoPage(
        containerColor = MochiTheme.colorScheme.background,
        topBar = {
            MemoTitleBar(
                title = EntryType.fromName(entry?.type).label,
                navigationIcon = { MemoBackButton(onClick = onBack) },
                actions = {
                    var expanded by remember { mutableStateOf(false) }
                    MochiPopoverBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        popover = {
                            MemoTextButton(onClick = {
                                expanded = false
                                entry?.let { onNavigate(Routes.entryEdit(it.id)) }
                            }, modifier = Modifier.fillMaxWidth()) { Text("编辑记录") }
                            MemoTextButton(onClick = {
                                expanded = false
                                showDelete = true
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text("删除记录", color = MochiTheme.colorScheme.error)
                            }
                        },
                    ) {
                        MemoIconButton(onClick = { expanded = true }) {
                            MochiLucideIcon("ellipsis-vertical", contentDescription = "更多操作")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        val e = entry
        if (e == null) {
            EmptyState(message = "正在加载条目…", modifier = Modifier.padding(innerPadding))
            return@MemoPage
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = e.title,
                style = MochiTheme.textStyles.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${EntryType.fromName(e.type).label} · ${formatFullDateTime(e.eventTime)}",
                style = MochiTheme.textStyles.bodySmall,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            if (e.type == "DOSE") {
                val unit = DoseUnit.fromName(e.doseUnit)
                Text(
                    text = "剂量：${com.fangshen.manual.core.formatDoseBD(e.doseAmount?.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)} ${unit.shortLabel}（${Route.fromName(e.route).label}）",
                    style = MochiTheme.textStyles.bodyLarge,
                )
            }
            if (e.type == "SCHEDULE") {
                Text(
                    text = com.fangshen.manual.alarm.repeatOptions[e.repeatDays].orEmpty() +
                        if (e.notify) " · 已设置到点提醒" else " · 未设置提醒",
                    style = MochiTheme.textStyles.bodyMedium,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            e.content?.takeIf { it.isNotBlank() }?.let { content ->
                MemoCard(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = content,
                        style = MochiTheme.textStyles.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            e.attachmentUri?.let { uri ->
                AttachmentViewer(
                    uri = uri,
                    type = e.type,
                    durationMs = e.durationMs,
                    context = context,
                )
            }
            Box(Modifier.padding(bottom = 24.dp))
        }
    }

    if (showDelete) {
        ConfirmDialog(
            title = "删除条目",
            message = "确认删除「${entry?.title ?: ""}」吗？",
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                showDelete = false
                viewModel.delete(onDone = onBack)
            },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun AttachmentViewer(
    uri: String,
    type: String,
    durationMs: Long?,
    context: Context,
) {
    val parsed = Uri.parse(uri)
    MemoCard(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            val (displayName, bitmap) = rememberAttachment(parsed, if (type == "PHOTO") 1080 else null)
            when (type) {
                "PHOTO" -> {
                    bitmap?.let {
                        androidx.compose.foundation.Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "照片",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
                        )
                    }
                }
                "VOICE" -> {
                    durationMs?.let { Text("时长：${formatDuration(it)}") }
                    var player: MediaPlayer? by remember { mutableStateOf(null) }
                    var playing by remember { mutableStateOf(false) }
                    DisposableEffect(uri) {
                        onDispose {
                            player?.release()
                        }
                    }
                    MemoButton(primary = true, onClick = {
                        if (playing) {
                            player?.pause()
                            playing = false
                        } else {
                            try {
                                val p = MediaPlayer().apply {
                                    setDataSource(context, parsed)
                                    prepare()
                                    setOnCompletionListener { playing = false }
                                }
                                p.start()
                                player = p
                                playing = true
                            } catch (e: Exception) {
                                playing = false
                            }
                        }
                    }) {
                        MochiLucideIcon(
                            name = if (playing) "square" else "play",
                            contentDescription = null,
                        )
                        Text(if (playing) "停止" else "播放", modifier = Modifier.padding(start = 8.dp))
                    }
                }
                else -> {
                    MemoTextButton(onClick = {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            setDataAndType(parsed, context.contentResolver.getType(parsed))
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(intent) }
                    }) {
                        Text("打开文件：${displayName ?: "未知"}")
                    }
                }
            }
        }
    }
}
