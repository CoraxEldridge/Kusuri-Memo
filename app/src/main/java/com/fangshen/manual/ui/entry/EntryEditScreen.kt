package com.fangshen.manual.ui.entry

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoPage
import com.fangshen.manual.ui.components.MemoField
import com.fangshen.manual.ui.components.MemoTimeDialog
import com.fangshen.manual.ui.components.MemoDateDialog
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import android.Manifest
import android.app.Application
import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.core.formatDuration
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.model.EntryType
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoSwitch
import com.fangshen.manual.ui.components.MemoTextButton
import java.io.File
import ui.feice.mochi.basic.MochiChip

@Composable
fun EntryEditScreen(
    onBack: () -> Unit,
    viewModel: EntryEditViewModel,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = context.applicationContext as Application

    // 通知权限（日程提醒需要）
    fun saveSchedule() {
        if (com.fangshen.manual.alarm.AlarmScheduler.notificationsEnabled(context)) {
            viewModel.save(form.title, onDone = onBack)
        } else {
            viewModel.update { it.copy(notify = false, error = "通知未开启。请在系统设置中开启，或关闭提醒后保存。") }
        }
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { saveSchedule() }

    // 语音录制
    var hasMicPermission by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasMicPermission = granted }
    LaunchedEffect(viewModel.type) {
        if (viewModel.type != "VOICE") return@LaunchedEffect
        hasMicPermission = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    var recorder: MediaRecorder? by remember { mutableStateOf(null) }
    var recording by remember { mutableStateOf(false) }
    var recordingFile: File? by remember { mutableStateOf(null) }
    var recordStartMs by remember { mutableStateOf(0L) }
    var previewPlayer: MediaPlayer? by remember { mutableStateOf(null) }
    var previewPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(form.attachmentUri) {
        // 音频预览：停止播放
        previewPlayer?.release()
        previewPlayer = null
        previewPlaying = false
    }
    DisposableEffect(Unit) {
        onDispose {
            recorder?.stop()
            recorder?.release()
            previewPlayer?.release()
        }
    }

    EntryScaffold(
        title = EntryType.fromName(viewModel.type).label,
        onBack = onBack,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            form.error?.let { error ->
                Text(
                    text = error,
                    style = MochiTheme.textStyles.bodyMedium,
                    color = MochiTheme.colorScheme.error,
                )
            }
            if (viewModel.type.isEmpty()) {
                if (form.error == null) Text("正在读取记录…")
                return@Column
            }
            val draft = form.dose
            if (draft != null) {
                Text(form.title, style = MochiTheme.textStyles.titleLarge)
                DoseFields(draft, form.drug) { value ->
                    viewModel.update { it.copy(dose = value, error = null) }
                }
                Text("服药时间  ${formatEventTime(form.eventTime)}")
                DateTimePickers(form.eventTime) { time ->
                    viewModel.update { it.copy(eventTime = time, error = null) }
                }
            } else MemoField(
                value = form.title,
                onValueChange = { v -> viewModel.update { it.copy(title = v) } },
                label = "标题",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            MemoField(
                value = form.content,
                onValueChange = { v -> viewModel.update { it.copy(content = v) } },
                label = if (draft != null) "备注" else "内容",
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 6,
            )

            when (EntryType.fromName(viewModel.type)) {
                EntryType.VOICE -> {
                    Text(
                        text = if (form.durationMs != null) {
                            "已录制 ${formatDuration(form.durationMs!!)}"
                        } else {
                            "点击麦克风开始录音"
                        },
                        style = MochiTheme.textStyles.bodyMedium,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MemoButton(
                            primary = true,
                            onClick = {
                                if (recording) {
                                    recorder?.stop()
                                    recorder?.release()
                                    recorder = null
                                    recording = false
                                    val ms = System.currentTimeMillis() - recordStartMs
                                    viewModel.setDuration(ms)
                                    recordingFile?.let { file ->
                                        viewModel.update { it.copy(attachmentUri = file.toURI().toString()) }
                                    }
                                } else {
                                    try {
                                        val dir = File(app.filesDir, "voice").apply { mkdirs() }
                                        val file = File(dir, "voice_${System.currentTimeMillis()}.aac")
                                        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            MediaRecorder(app)
                                        } else {
                                            @Suppress("DEPRECATION")
                                            MediaRecorder()
                                        }
                                        r.setAudioSource(MediaRecorder.AudioSource.MIC)
                                        r.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
                                        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                        r.setOutputFile(file.absolutePath)
                                        r.prepare()
                                        r.start()
                                        recorder = r
                                        recording = true
                                        recordStartMs = System.currentTimeMillis()
                                        recordingFile = file
                                    } catch (e: Exception) {
                                        recording = false
                                        recorder = null
                                        viewModel.update { it.copy(error = "录音失败：${e.message}") }
                                    }
                                }
                            },
                            enabled = hasMicPermission,
                        ) {
                            MochiLucideIcon(
                                name = if (recording) "square" else "mic",
                                contentDescription = if (recording) "停止" else "录音",
                            )
                            Text(
                                text = if (recording) "停止录音" else "开始录音",
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                        form.attachmentUri?.let { uri ->
                            MemoTextButton(onClick = {
                                if (previewPlaying) {
                                    previewPlayer?.pause()
                                    previewPlaying = false
                                } else {
                                    try {
                                        val player = MediaPlayer().apply {
                                            setDataSource(context, Uri.parse(uri))
                                            prepare()
                                            setOnCompletionListener {
                                                previewPlaying = false
                                            }
                                        }
                                        player.start()
                                        previewPlayer = player
                                        previewPlaying = true
                                    } catch (e: Exception) {
                                        previewPlaying = false
                                    }
                                }
                            }) {
                                MochiLucideIcon(
                                    name = if (previewPlaying) "square" else "play",
                                    contentDescription = null,
                                )
                                Text("试听", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                    if (!hasMicPermission) {
                        Text(
                            text = "需要麦克风权限才能录音。请授予 RECORD_AUDIO 权限。",
                            style = MochiTheme.textStyles.bodySmall,
                            color = MochiTheme.colorScheme.error,
                        )
                        MemoTextButton(onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                            Text("重新请求权限")
                        }
                    }
                }
                EntryType.SCHEDULE -> {
                    MemoField(
                        value = formatEventTime(form.eventTime),
                        onValueChange = {},
                        readOnly = true,
                        label = "日程时间",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "到点提醒",
                                style = MochiTheme.textStyles.bodyLarge,
                            )
                            Text(
                                text = "在日程时间发送通知提醒",
                                style = MochiTheme.textStyles.bodySmall,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MemoSwitch(
                            label = "日程提醒",
                            checked = form.notify,
                            onCheckedChange = { v ->
                                viewModel.update { it.copy(notify = v, error = null) }
                            },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.fangshen.manual.alarm.repeatOptions.forEach { (days, label) ->
                            MochiChip(
                                selected = form.repeatDays == days,
                                onClick = { viewModel.update { it.copy(repeatDays = days, error = null) } },
                                label = label,
                            )
                        }
                    }
                    DateTimePickers(
                        timeMillis = form.eventTime,
                        onTimeChange = { millis -> viewModel.update { it.copy(eventTime = millis) } },
                    )
                }
                else -> {
                    form.attachmentUri?.let { uri ->
                        AttachmentSummary(
                            uri = uri,
                            type = viewModel.type,
                            context = context,
                        )
                    }
                }
            }
            MemoButton(
                primary = true,
                onClick = {
                    when {
                        viewModel.type != "SCHEDULE" || !form.notify -> viewModel.save(form.title, onDone = onBack)
                        form.repeatDays == 0 && form.eventTime <= System.currentTimeMillis() ->
                            viewModel.update { it.copy(error = "请选择未来的提醒时间") }
                        Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                            android.content.pm.PackageManager.PERMISSION_GRANTED ->
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> saveSchedule()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存")
            }
            MemoButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("取消")
            }
            Box(Modifier.padding(bottom = 24.dp))
        }
    }
}

@Composable
internal fun DateTimePickers(
    timeMillis: Long,
    onTimeChange: (Long) -> Unit,
) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MemoTextButton(onClick = { showDate = true }) { Text("选择日期") }
        MemoTextButton(onClick = { showTime = true }) { Text("选择时间") }
    }
    if (showDate) {
        MemoDateDialog(timeMillis, { showDate = false }) {
            onTimeChange(it)
            showDate = false
        }
    }
    if (showTime) {
        MemoTimeDialog(timeMillis, { showTime = false }) {
            onTimeChange(it)
            showTime = false
        }
    }
}

@Composable
private fun AttachmentSummary(
    uri: String,
    type: String,
    context: Context,
) {
    val parsed = Uri.parse(uri)
    MemoCard(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            val (displayName, bitmap) = rememberAttachment(parsed, if (type == "PHOTO") 720 else null)
            Text(
                text = "附件：" + (displayName ?: "未知"),
                style = MochiTheme.textStyles.bodyMedium,
            )
            if (type == "PHOTO") {
                bitmap?.let {
                    androidx.compose.foundation.Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "照片预览",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
) {
    MemoPage(
        containerColor = MochiTheme.colorScheme.background,
        topBar = {
            MemoTitleBar(
                title = title,
                navigationIcon = { MemoBackButton(onClick = onBack) },
            )
        },
    ) { innerPadding -> content(innerPadding) }
}
