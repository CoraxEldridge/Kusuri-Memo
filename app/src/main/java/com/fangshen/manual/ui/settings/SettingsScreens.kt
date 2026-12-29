package com.fangshen.manual.ui.settings

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.alarm.AlarmScheduler
import com.fangshen.manual.alarm.nextOccurrence
import com.fangshen.manual.alarm.repeatOptions
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.BackupFiles
import com.fangshen.manual.data.BackupTransfer
import com.fangshen.manual.data.JsonData
import com.fangshen.manual.data.decodeImportJson
import com.fangshen.manual.data.describeImportData
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.ui.components.ConfirmDialog
import com.fangshen.manual.ui.components.EmptyState
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoDialog
import com.fangshen.manual.ui.components.MemoFab
import com.fangshen.manual.ui.components.MemoSwitch
import com.fangshen.manual.ui.components.MemoTextButton
import com.fangshen.manual.ui.entry.ScheduleListViewModel
import com.fangshen.manual.ui.navigation.Routes
import com.fangshen.manual.ui.profile.DISORDER_DESCRIPTIONS
import com.fangshen.manual.ui.profile.DisorderCategory
import com.fangshen.manual.ui.profile.DisorderRecord
import com.fangshen.manual.ui.profile.ProfileUiState
import com.fangshen.manual.ui.profile.PhysicalSaveState
import com.fangshen.manual.ui.profile.ProfileViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleListScreen(
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: ScheduleListViewModel,
) {
    val items by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var now by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var precise by remember { mutableStateOf(AlarmScheduler.precise(context)) }
    var requestSettings by remember { mutableStateOf(false) }
    val showError: (String) -> Unit = { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    var canNotify by remember { mutableStateOf(AlarmScheduler.notificationsEnabled(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        now = System.currentTimeMillis()
        precise = AlarmScheduler.precise(context)
        canNotify = AlarmScheduler.notificationsEnabled(context)
        onPauseOrDispose { }
    }
    var pendingDelete by remember { mutableStateOf<EntryEntity?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("日程", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    MemoIconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        floatingActionButton = {
            MemoFab(
                onClick = { onNavigate(Routes.entryNew("SCHEDULE")) },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "新建日程")
            }
        },
    ) { innerPadding ->
        if (items.isEmpty()) {
            EmptyState(
                message = "暂无日程。点击右下角按钮新建日程。",
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }
        val ordered = remember(items, now) {
            items.map { it to it.nextOccurrence(now) }.sortedBy { it.second ?: Long.MAX_VALUE }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ordered, key = { it.first.id }) { (entry, next) ->
                MemoCard(
                    onClick = { onNavigate(Routes.entryEdit(entry.id)) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = formatEventTime(next ?: entry.eventTime, now),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = repeatOptions[entry.repeatDays].orEmpty() + " · " + when {
                                    next == null -> "已到期"
                                    !entry.notify -> "提醒已关闭"
                                    !canNotify -> "系统通知已关闭"
                                    !precise -> "非精确提醒，可能延迟"
                                    else -> "提醒已开启"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!canNotify && entry.notify && next != null) {
                                MemoTextButton(onClick = { requestSettings = true }) { Text("开启系统通知") }
                            }
                        }
                        MemoSwitch(
                            label = "提醒：${entry.title}",
                            checked = entry.notify && next != null,
                            enabled = next != null,
                            onCheckedChange = { enabled ->
                                if (enabled && !canNotify) requestSettings = true
                                else viewModel.toggle(entry, enabled, showError)
                            },
                        )
                        MemoIconButton(onClick = { pendingDelete = entry }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "删除")
                        }
                    }
                }
            }
        }
    }

    if (requestSettings) {
        ConfirmDialog(
            title = "系统通知已关闭",
            message = "请允许应用发送通知，并开启日程提醒通道。返回后可检查提醒开关。",
            confirmText = "打开设置",
            onConfirm = {
                requestSettings = false
                context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")))
            },
            onDismiss = { requestSettings = false },
        )
    }
    pendingDelete?.let { entry ->
        ConfirmDialog(
            title = "删除日程",
            message = "确认删除「${entry.title}」吗？",
            confirmText = "删除",
            onConfirm = {
                pendingDelete = null
                viewModel.delete(entry, onDone = {})
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var addingTo by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<Pair<String, DisorderRecord>?>(null) }
    var infoFor by remember { mutableStateOf<String?>(null) }

    SimpleScaffold(title = "个人画像", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(it)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MemoCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "精神障碍统计",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "共 ${state.total} 项 · 涉及 ${state.usedCategories} / 11 个类别",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "点选具体障碍条目即记入统计；未列出的条目可用卡片右上角 + 自行添加。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val saveState by viewModel.physicalSaveState.collectAsStateWithLifecycle()
            PhysicalDataCard(state, saveState, viewModel::savePhysical)
            state.groups.forEach { group ->
                DisorderCategoryCard(
                    group = group,
                    onToggle = { item -> viewModel.toggleItem(group.name, item) },
                    onAdd = { addingTo = group.name },
                    onDelete = { record -> pendingDelete = group.name to record },
                    onShowInfo = { item -> infoFor = item },
                )
            }
        }
    }

    infoFor?.let { name ->
        DisorderInfoDialog(
            name = name,
            description = DISORDER_DESCRIPTIONS[name],
            onDismiss = { infoFor = null },
        )
    }
    addingTo?.let { category ->
        AddDisorderDialog(
            category = category,
            onDismiss = { addingTo = null },
            onConfirm = { name, note ->
                viewModel.addRecord(category, name, note)
                addingTo = null
            },
        )
    }
    pendingDelete?.let { (category, record) ->
        ConfirmDialog(
            title = "删除记录",
            message = "确认删除「${record.name}」吗？",
            confirmText = "删除",
            onConfirm = {
                viewModel.deleteRecord(category, record)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** 细分障碍条目：圆角胶囊，点击选中、长按弹出简介 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DisorderChip(
    item: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
    ) {
        Text(
            text = item,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** 身体基本数据卡：性别/体重/身高，供联用预警的画像条件使用 */
@Composable
private fun PhysicalDataCard(
    state: ProfileUiState,
    saveState: PhysicalSaveState,
    onSave: (String?, Int?, Int?) -> Unit,
) {
    var sex by remember(state.sex) { mutableStateOf(state.sex) }
    var weight by remember(state.weightKg) { mutableStateOf(state.weightKg?.toString().orEmpty()) }
    var height by remember(state.heightCm) { mutableStateOf(state.heightCm?.toString().orEmpty()) }
    val w = weight.toIntOrNull()
    val h = height.toIntOrNull()
    val changed = sex != state.sex || w != state.weightKg || h != state.heightCm
    val saving = saveState == PhysicalSaveState.SAVING
    MemoCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "身体数据",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "用于部分联用预警按性别或体重区间生效；不填则相应条件不触发。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiChip(
                    selected = sex == "MALE",
                    enabled = !saving,
                    onClick = { sex = if (sex == "MALE") null else "MALE" },
                    label = "男",
                )
                MochiChip(
                    selected = sex == "FEMALE",
                    enabled = !saving,
                    onClick = { sex = if (sex == "FEMALE") null else "FEMALE" },
                    label = "女",
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = weight,
                    readOnly = saving,
                    onValueChange = { weight = it.filter(Char::isDigit).take(3) },
                    label = { Text("体重 (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = height,
                    readOnly = saving,
                    onValueChange = { height = it.filter(Char::isDigit).take(3) },
                    label = { Text("身高 (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "BMI " + run {
                        if (w != null && h != null && h > 0) String.format("%.1f", w / (h / 100.0) / (h / 100.0)) else "—"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp))
                MemoButton(primary = true, enabled = changed && !saving, onClick = { onSave(sex, w, h) }) {
                    Text(when {
                        saving -> "保存中…"
                        changed -> "保存"
                        saveState == PhysicalSaveState.SAVED || sex != null || w != null || h != null -> "已保存"
                        else -> "保存"
                    })
                }
            }
            if (changed && saveState == PhysicalSaveState.FAILED) {
                Text("保存失败，请重试。", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** 单个障碍类别卡片：标题、记录数徽标、细分条目 chips、自定义记录 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisorderCategoryCard(
    group: DisorderCategory,
    onToggle: (String) -> Unit,
    onAdd: () -> Unit,
    onDelete: (DisorderRecord) -> Unit,
    onShowInfo: (String) -> Unit,
) {
    MemoCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (group.count == 0) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (group.count == 0) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                ) {
                    Text(
                        text = group.count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
                MemoIconButton(onClick = onAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = "添加" + group.name + "的自定义记录")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                group.items.forEach { item ->
                    DisorderChip(
                        item = item,
                        selected = item in group.selected,
                        onClick = { onToggle(item) },
                        onLongClick = { onShowInfo(item) },
                    )
                }
            }
            group.custom.forEach { record ->
                DisorderRecordRow(record = record, onDelete = onDelete)
            }
        }
    }
}

/** 长按障碍条目时弹出的简介对话框 */
@Composable
private fun DisorderInfoDialog(
    name: String,
    description: String?,
    onDismiss: () -> Unit,
) {
    MemoDialog(
        onDismissRequest = onDismiss,
        title = { Text(name, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = description ?: "暂无该障碍的简介。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "简介仅供了解，不构成诊断依据；诊断与治疗请遵精神科医师。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            MemoTextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

/** 自定义记录行：名称、备注、日期，右侧删除 */
@Composable
private fun DisorderRecordRow(
    record: DisorderRecord,
    onDelete: (DisorderRecord) -> Unit,
) {
    Row(verticalAlignment = Alignment.Top) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = record.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (record.note.isNotEmpty()) {
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (record.time > 0L) {
                Text(
                    text = remember(record.time) {
                        SimpleDateFormat("yyyy年M月d日", Locale.getDefault()).format(Date(record.time))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        MemoIconButton(onClick = { onDelete(record) }) {
            Icon(Icons.Rounded.Delete, contentDescription = "删除")
        }
    }
}

/** 添加自定义障碍记录：名称必填、备注可选 */
@Composable
private fun AddDisorderDialog(
    category: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, note: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    MemoDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加到$category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "该类别下未列出的障碍可在此自行添加。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("障碍名称（如：重度抑郁障碍）") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            MemoTextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name, note) },
                enabled = name.isNotBlank(),
            ) { Text("添加") }
        },
        dismissButton = {
            MemoTextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

/** 已解析、等待用户确认的导入备份。 */
internal enum class ClearScope(val title: String, val description: String) {
    DOSES("清空服药记录", "清除服药条目和批次信息，保留笔记、日程、画像及处方。"),
    PROFILE("清空个人画像", "清除身体数据和障碍记录，保留全部台账。"),
    LEDGER("清空台账记录", "清除服药、日程、笔记及附件条目，并取消日程提醒。"),
    BOTH("清空台账和个人画像", "清除台账和画像并取消提醒，保留自定义内容、处方与报告。"),
    RESET("恢复初始设置和数据", "重置设置并清空台账、画像、自定义内容、处方和报告。保留恢复快照和附件原文件。"),
}

internal data class ImportCandidate(
    val data: JsonData,
    val summary: String,
    val bundle: BackupFiles? = null,
    val snapshot: File? = null,
)

class DataManagementViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val app = getApplication<FangShenApplication>()
    private val transfer = BackupTransfer(app, app.jsonDataStore)
    internal var preview by mutableStateOf<ImportCandidate?>(null)
        private set
    internal var progress by mutableStateOf<String?>(null)
        private set
    internal var message by mutableStateOf<String?>(null)

    internal fun dismissPreview() {
        val bundle = preview?.bundle
        preview = null
        if (bundle != null) viewModelScope.launch(Dispatchers.IO) { bundle.dispose() }
    }

    override fun onCleared() {
        val folder = preview?.bundle ?: return
        java.util.concurrent.ForkJoinPool.commonPool().execute { folder.dispose() }
    }

    private fun runTransfer(label: String, task: suspend () -> String?) {
        if (progress != null) return
        progress = label
        message = null
        viewModelScope.launch {
            try {
                message = task()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "操作失败，${e.message ?: "请检查文件和存储空间"}"
            } finally {
                progress = null
            }
        }
    }

    internal fun exportFull(uri: Uri) = runTransfer("正在导出完整备份…") {
        withContext(Dispatchers.IO) { transfer.export(uri) }
        "完整备份已保存"
    }

    internal fun openPreview(task: suspend () -> ImportCandidate) = runTransfer("正在校验备份…") {
        preview = task()
        null
    }

    /** 整份数据的 JSON 文本（服药记录 + 个人画像 + 自定义药物） */
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        getApplication<FangShenApplication>().jsonDataStore.exportJsonString()
    }

    /** 写出导出到外部私有目录 export/ 并返回文件 */
    suspend fun exportFile(): File = withContext(Dispatchers.IO) {
        getApplication<FangShenApplication>().jsonDataStore.writeExportCopy()
    }

    /** 解析 JSON 备份文本并生成导入预览，此时不会改动现有数据。 */
    internal suspend fun readImportText(raw: String): ImportCandidate = withContext(Dispatchers.IO) {
        parseImport(raw)
    }

    internal suspend fun readImportFile(uri: Uri): ImportCandidate = withContext(Dispatchers.IO) {
        val stream = app.contentResolver.openInputStream(uri) ?: throw java.io.IOException("无法打开文件")
        stream.buffered().use { input ->
            input.mark(4)
            val zip = input.read() == 0x50 && input.read() == 0x4b
            input.reset()
            if (zip) {
                val bundle = transfer.preview(input)
                ImportCandidate(bundle.data, bundle.summary(), bundle)
            } else {
                val reader = input.bufferedReader()
                val buffer = CharArray(8192)
                parseImport(buildString {
                    while (true) {
                        val n = reader.read(buffer)
                        if (n < 0) break
                        require(length + n <= MAX_IMPORT_CHARS) { "备份文件过大，无法导入" }
                        append(buffer, 0, n)
                    }
                })
            }
        }
    }

    internal suspend fun previousSave() = withContext(Dispatchers.IO) {
        val data = app.jsonDataStore.previousSave()
        ImportCandidate(data, describeImportData(data))
    }

    internal suspend fun previousImport() = withContext(Dispatchers.IO) {
        val raw = app.jsonDataStore.beforeImport()
        val data = decodeImportJson(raw)
        val docs = app.jsonDataStore.snapshotFolder(raw)
        val extra = if (docs == null) "" else "，含处方和报告快照"
        ImportCandidate(data, describeImportData(data) + extra, snapshot = docs)
    }

    private fun parseImport(raw: String): ImportCandidate {
        if (raw.length > MAX_IMPORT_CHARS) throw IllegalArgumentException("备份文件过大，无法导入")
        val data = decodeImportJson(raw)
        return ImportCandidate(data, describeImportData(data))
    }

    internal fun confirmImport(merge: Boolean) {
        val candidate = preview ?: return
        preview = null
        runTransfer("正在导入并更新日程…") {
            withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                try {
                    val previous = app.jsonDataStore.snapshot()
                    val data = candidate.bundle?.let { transfer.restore(it, merge) }
                        ?: app.jsonDataStore.importData(candidate.data, candidate.snapshot, merge)
                    app.contentRepository.applyCustom()
                    previous.entries.filter { it.type == "SCHEDULE" && it.notify }
                        .forEach { AlarmScheduler.cancel(app, it.id) }
                    AlarmScheduler.rescheduleAll(app, data.entries)
                    if (merge) "合并完成，新增 ${data.entries.size - previous.entries.size} 条台账"
                    else "恢复完成，${candidate.summary}"
                } finally {
                    candidate.bundle?.dispose()
                }
            }
        }
    }

    internal fun clear(scope: ClearScope) = runTransfer("正在保存快照…") {
        withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
            val store = app.jsonDataStore
            val removed = synchronized(store) {
                val data = store.snapshot()
                val next = when (scope) {
                    ClearScope.DOSES -> data.copy(entries = data.entries.filterNot { it.type == "DOSE" }, doseOrigins = emptyMap())
                    ClearScope.PROFILE -> data.copy(profile = emptyList())
                    ClearScope.LEDGER -> data.copy(entries = emptyList(), doseOrigins = emptyMap())
                    ClearScope.BOTH -> data.copy(entries = emptyList(), doseOrigins = emptyMap(), profile = emptyList())
                    ClearScope.RESET -> JsonData()
                }
                val empty = if (scope == ClearScope.RESET) store.dir.resolve(".empty-" + java.util.UUID.randomUUID()) else null
                store.importData(next, empty)
                if (scope == ClearScope.DOSES || scope == ClearScope.PROFILE) emptyList()
                else data.entries.filter { it.type == "SCHEDULE" && it.notify }
            }
            removed.forEach { AlarmScheduler.cancel(app, it.id) }
            if (scope == ClearScope.RESET) app.contentRepository.applyCustom()
            "已完成「${scope.title}」，可通过操作前快照恢复"
        }
    }

    companion object {
        private const val MAX_IMPORT_CHARS = 20_000_000

        fun provideFactory(app: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = DataManagementViewModel(app) as T
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataManagementScreen(
    onBack: () -> Unit,
    viewModel: DataManagementViewModel,
) {
    var pendingClear by remember { mutableStateOf<ClearScope?>(null) }
    val dataMessage = viewModel.message
    val scroll = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(dataMessage) {
        if (dataMessage != null) scroll.animateScrollTo(0)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sync = (context.applicationContext as FangShenApplication).migrationSync
    val syncing by sync.enabled.collectAsStateWithLifecycle()
    val syncStatus by sync.status.collectAsStateWithLifecycle()
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        if (it != null) sync.configure(it)
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {
        if (it != null) viewModel.exportFull(it)
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.openPreview { viewModel.readImportFile(uri) }
    }
    viewModel.progress?.let { label ->
        MemoDialog(
            onDismissRequest = {},
            text = { Column { Text(label); androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()) } },
            confirmButton = {},
        )
    }

    SimpleScaffold(title = "数据管理", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(it)
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (dataMessage != null) {
                MemoCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = dataMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            LegacyMigration(firstLaunch = false)
            MemoCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("自动备份", style = MaterialTheme.typography.titleMedium)
                    Text("选择手机中的专用文件夹后，数据变更会自动保存为完整 ZIP，保留最近两份。备份未加密，关闭同步后已保存的文件仍会保留。可通过「导入备份」恢复。",
                        style = MaterialTheme.typography.bodyMedium)
                    Text(syncStatus, style = MaterialTheme.typography.bodySmall)
                    MemoTextButton(onClick = { folderPicker.launch(null) }) {
                        Text(if (syncing) "更换目录" else "选择目录并开启同步")
                    }
                    if (syncing) {
                        MemoTextButton(onClick = sync::request) { Text("立即同步") }
                        MemoTextButton(onClick = { sync.configure(null) }) { Text("关闭同步") }
                    }
                }
            }
            DataCard(
                title = "导出完整备份（ZIP）",
                description = "包含台账、画像、设置、自定义内容、处方、报告及关联附件。文件未加密，请保存在可信位置。附件不可读时将停止导出。",
                buttonText = "保存完整备份",
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
                    exportPicker.launch("Kusuri Memo-$stamp.zip")
                },
            )
            DataCard(
                title = "导入备份（ZIP / JSON）",
                description = "先检查内容，再选择合并或覆盖。旧版 JSON 不会改动处方和报告。",
                buttonText = "选择备份文件",
                onClick = { importPicker.launch(arrayOf("*/*")) },
            )
            DataCard(
                title = "从剪贴板导入",
                description = "读取此前用「复制到剪切板」导出的 JSON 文本，同样会先预览并确认。",
                buttonText = "读取剪贴板",
                onClick = {
                    scope.launch {
                        val raw = runCatching {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        }.getOrNull()
                        if (raw.isNullOrBlank()) {
                            viewModel.message = "剪贴板里没有可导入的文本"
                        } else {
                            viewModel.openPreview { viewModel.readImportText(raw) }
                        }
                    }
                },
            )
            DataCard(
                title = "恢复上次保存前的数据",
                description = "台账、画像、设置或自定义内容写入前自动备份一次，不包含独立的处方和报告文件。",
                buttonText = "查看自动备份",
                onClick = { viewModel.openPreview { viewModel.previousSave() } },
            )
            DataCard(
                title = "恢复上次导入或清理前的数据",
                description = "导入或清理前自动保留快照。涉及处方和报告时一并保留，下一次操作将替换快照。",
                buttonText = "预览备份",
                onClick = {
                    viewModel.openPreview { viewModel.previousImport() }
                },
            )
            DataCard(
                title = "导出数据（JSON）",
                description = "把服药记录、个人画像与自定义药物导出为 JSON 文件，" +
                    "存放在应用外部私有目录，可通过系统分享发送出去。",
                buttonText = "导出并分享",
                onClick = {
                    scope.launch {
                        val file = try {
                            viewModel.exportFile()
                        } catch (_: java.io.IOException) {
                            viewModel.message = "导出失败，请检查存储空间"
                            return@launch
                        }
                        val uri = runCatching {
                            FileProvider.getUriForFile(
                                context,
                                context.packageName + ".fileprovider",
                                file,
                            )
                        }.getOrNull()
                        if (uri == null) {
                            viewModel.message = "导出失败：无法生成分享链接"
                            return@launch
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_TITLE, "Kusuri Memo数据导出")
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "分享数据"))
                        }.onFailure { viewModel.message = "导出成功，但没有可用分享应用" }
                    }
                },
            )
            DataCard(
                title = "复制数据到剪切板",
                description = "整份 JSON 文本直接复制到系统剪切板，可粘贴到任意应用。",
                buttonText = "复制到剪切板",
                onClick = {
                    scope.launch {
                        val json = viewModel.exportJson()
                        val clipboard = context
                            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        viewModel.message = runCatching {
                            clipboard.setPrimaryClip(ClipData.newPlainText("Kusuri Memo数据", json))
                            "已复制 " + json.length + " 字符到剪切板"
                        }.getOrElse { "复制失败，请使用导出文件功能" }
                    }
                },
            )
            ClearScope.entries.forEach { option ->
                DataCard(
                    title = option.title,
                    description = option.description,
                    buttonText = "确认范围",
                    onClick = { pendingClear = option },
                )
            }
        }
    }

    pendingClear?.let { option ->
        ConfirmDialog(
            title = option.title,
            message = option.description + "继续操作会替换上一次导入或清理前的快照。",
            confirmText = "确认清理",
            onConfirm = {
                pendingClear = null
                viewModel.clear(option)
            },
            onDismiss = { pendingClear = null },
        )
    }

    viewModel.preview?.let { candidate ->
        MemoDialog(
            onDismissRequest = viewModel::dismissPreview,
            title = { Text("导入预览") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(candidate.summary)
                    if (candidate.bundle == null && candidate.snapshot == null) {
                        Text("JSON 只保留附件链接，换机后可能无法打开。处方和报告保持不变。")
                    } else {
                        Text("覆盖会同时替换本机处方和报告。", color = MaterialTheme.colorScheme.error)
                    }
                    if (candidate.snapshot == null) {
                        Text("合并保留本机设置、同名文件和已有记录，补充新内容。冲突的自建药物会阻止合并。")
                    }
                    Text("本次操作前将自动保存一份本机快照，替换上一次快照。")
                }
            },
            confirmButton = {
                if (candidate.snapshot == null) MemoTextButton(onClick = { viewModel.confirmImport(true) }) { Text("合并") }
                MemoTextButton(onClick = { viewModel.confirmImport(false) }) {
                    Text("覆盖恢复", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { MemoTextButton(onClick = viewModel::dismissPreview) { Text("取消") } },
        )
    }
}

@Composable
private fun DataCard(
    title: String,
    description: String,
    buttonText: String,
    onClick: () -> Unit,
) {
    MemoCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MemoButton(
                onClick = onClick,
            ) { Text(buttonText) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    var showEgg by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showEgg) AboutEasterEgg(onDismiss = { showEgg = false })
    var taps by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var lastTap by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(lastTap) {
        if (taps > 0) {
            kotlinx.coroutines.delay(2_000)
            taps = 0
        }
    }
    SimpleScaffold(title = "关于", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(it)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MochiSurface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = {
                    val now = android.os.SystemClock.elapsedRealtime()
                    taps = if (now - lastTap > 2_000L) 1 else taps + 1
                    lastTap = now
                    if (taps == 5) {
                        taps = 0
                        showEgg = true
                    }
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kusuri Memo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = when (taps) {
                            3, 4 -> "再点 ${5 - taps} 次就能发现彩蛋"
                            else -> "版本 ${com.fangshen.manual.BuildConfig.VERSION_NAME} · ${com.fangshen.manual.BuildConfig.APPLICATION_ID}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "一款面向精神科病人的药物手册类应用：记录服药与各类台账条目，" +
                            "示意性地推算血药浓度与效应权重变化，并提供代谢酶层面的相互作用提示。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "全部推算均为示意级模型（单室 Bateman 方程、效应线规则、简单权重抵消），" +
                            "未考虑临床药理学的完整复杂性，置信度很低。应用的核心价值是记录本身。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            UpdateCard()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisclaimerScreen(onBack: () -> Unit) {
    SimpleScaffold(title = "免责声明", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(it)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MemoCard(
                shape = RoundedCornerShape(20.dp),
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "重要提示：请先阅读",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "本应用不是医疗器械或医疗软件，不提供任何诊断、治疗或用药建议。" +
                            "应用内的血药浓度曲线、效应权重与相互作用提示全部是" +
                            "示意级别的简化模型，存在大量假设（固定表观分布容积、线性药代动力学、" +
                            "简单权重抵消等），置信度很低，仅可作为记录的视觉辅助，" +
                            "绝不能作为调整剂量、停药或合用药物的依据。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "用药请务必遵医嘱。如出现严重不适、自杀冲动或中毒表现，请立即寻求专业医疗帮助。",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    MemoIconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { innerPadding -> content(innerPadding) }
}
