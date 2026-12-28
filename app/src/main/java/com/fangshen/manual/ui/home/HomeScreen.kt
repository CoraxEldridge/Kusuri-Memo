package com.fangshen.manual.ui.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.WineBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.fangshen.manual.ui.common.acutePulse
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.tween
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.core.enzymeArrowsSuffix
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.engine.EffectEngine
import com.fangshen.manual.model.EffectSeverity
import com.fangshen.manual.model.ChartMode
import com.fangshen.manual.model.EffectUrgency
import com.fangshen.manual.model.EffectValence
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.model.effectCategory
import com.fangshen.manual.model.enabledIn
import com.fangshen.manual.ui.LocalApplication
import com.fangshen.manual.ui.components.ConfirmDialog
import com.fangshen.manual.ui.drawer.AppDrawer
import com.fangshen.manual.ui.effect.EffectDetailSheet
import com.fangshen.manual.ui.common.effectGroupColors
import com.fangshen.manual.ui.common.rememberLedgerFeedback
import com.fangshen.manual.ui.prescription.PrescriptionRepeatDialog
import com.fangshen.manual.ui.entry.DoseDraft
import com.fangshen.manual.ui.navigation.Routes
import com.fangshen.manual.ui.prescription.PrescriptionListViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel,
    prescriptionViewModel: PrescriptionListViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val app = LocalApplication.current as FangShenApplication
    val jsonData by app.contentRepository.state.collectAsStateWithLifecycle()
    val settings by remember { derivedStateOf { jsonData.settings } }
    val filteredEffects = remember(state.activeEffects, settings.effectDisplay) {
        state.activeEffects.filter { group ->
            effectCategory(group.name, group.displayChronic)?.enabledIn(settings.effectDisplay, group.weight) != false
        }
    }
    var drawerOpen by remember { mutableStateOf(false) }
    var highlightDrugId by remember { mutableStateOf<String?>(null) }
    var showDosingSheet by remember { mutableStateOf(false) }
    var showPrescriptions by remember { mutableStateOf(false) }
    var showDrink by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val feedback = rememberLedgerFeedback(snackbar)
    var actionTarget by remember { mutableStateOf<EntryEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<List<EntryEntity>?>(null) }
    var effectSheetName by remember { mutableStateOf("") }
    var showEffect by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: SecurityException) {
                // 忽略：无法持久化权限时仍尝试引用
            }
            onNavigate(Routes.entryNew("PHOTO", uri.toString()))
        }
    }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: SecurityException) {
                // 忽略
            }
            onNavigate(Routes.entryNew("FILE", uri.toString()))
        }
    }

    val onQuickEntry: (String) -> Unit = { type ->
        drawerOpen = false
        when (type) {
            "PHOTO" -> photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
            "FILE" -> filePicker.launch(arrayOf("*/*"))
            else -> onNavigate(Routes.entryNew(type))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text("Kusuri Memo", fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = { drawerOpen = true }) {
                            Icon(Icons.Rounded.Menu, contentDescription = "菜单")
                        }
                    },
                    actions = {
                        val updates = com.fangshen.manual.ui.settings.LocalUpdates.current
                        if (updates.auto && updates.update != null && !updates.checking) {
                            androidx.compose.material3.TextButton(onClick = { updates.visible = true }) {
                                Text("有更新")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FloatingActionButton(
                        onClick = { showDrink = true },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.WineBar, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text("喝酒", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FloatingActionButton(
                        onClick = {
                            prescriptionViewModel.refresh(quick = true)
                            showPrescriptions = true
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(Icons.Rounded.Receipt, contentDescription = "按处方服药")
                    }
                    FloatingActionButton(
                        onClick = { showDosingSheet = true },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "服药")
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
            ) {
                // 浓度图固定在顶部，所有药物共用时间轴。
                if (settings.chartMode != ChartMode.HIDDEN) ConcentrationChart(
                    drugs = state.drugs,
                    doses = state.chartDoses,
                    mode = settings.chartMode,
                    highlightedDrugId = highlightDrugId,
                    onLegendClick = { id ->
                        highlightDrugId = if (highlightDrugId == id) null else id
                    },
                    showAddictionCursor = settings.showAddictionCursor,
                    chartAnimation = settings.chartAnimation,
                    toleranceStates = state.effectResult.toleranceStates,
                    now = state.now,
                )

                val grouped by viewModel.timeline.collectAsStateWithLifecycle()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 208.dp),
                ) {
                    // 效应流式布局：紧跟在图像下方
                    item {
                        EffectPanel(
                            activeEffects = filteredEffects,
                            onEffectClick = { name -> effectSheetName = name; showEffect = true },
                        )
                    }

                    if (grouped.isEmpty()) {
                        item {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 24.dp),
                            ) {
                                Text(
                                    text = "暂无记录。点击右下角的加号记录服药，或点击上方的处方按钮批量记录。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {

                        grouped.forEach { (dayLabel, entriesInDay) ->
                            item(key = "label_$dayLabel", contentType = "day") {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.animateItem(placementSpec = tween(180))
                                        .padding(start = 16.dp, end = 16.dp, top = 3.dp, bottom = 4.dp),
                                )
                            }
                            items(
                                items = entriesInDay,
                                key = { it.id },
                                contentType = { "record" },
                            ) { entry ->
                                val drug = state.drugIndex[entry.drugId]
                                val suffix = remember(drug, state.activeDoseDrugs) {
                                    drug?.let { enzymeArrowsSuffix(it, state.activeDoseDrugs) }.orEmpty()
                                }
                                SwipeRecord(
                                    modifier = Modifier.animateItem(placementSpec = tween(180), fadeOutSpec = tween(100)),
                                    onDelete = { pendingDelete = listOf(entry) },
                                ) {
                                    EntryCard(
                                        entry = entry,
                                        drug = drug,
                                        now = state.now,
                                        onClick = {
                                            if (entry.type != "DOSE") onNavigate(Routes.entryDetail(entry.id))
                                            else highlightDrugId = if (highlightDrugId == entry.drugId) {
                                                null
                                            } else {
                                                entry.drugId
                                            }
                                        },
                                        onLongClick = { actionTarget = entry },
                                        nameSuffix = suffix,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 左侧抽屉（菜单按钮在顶栏标题左侧）
        LeftModalDrawer(
            visible = drawerOpen,
            onDismiss = { drawerOpen = false },
        ) {
            AppDrawer(
                onNavigate = { route ->
                    drawerOpen = false
                    onNavigate(route)
                },
                onClose = { drawerOpen = false },
            )
        }
    }

    // 始终组合抽屉，由 visible 驱动滑入/滑出动画
    DosingSheet(
        viewModel = viewModel,
        visible = showDosingSheet,
        favorites = settings.favoriteDrugs,
        onDismiss = { showDosingSheet = false },
        onRecorded = { result ->
            showDosingSheet = false
            feedback(result)
        },
    )

    if (showDrink) {
        DrinkDialog(
            viewModel = viewModel,
            onDismiss = { showDrink = false },
            onRecorded = { result ->
                showDrink = false
                feedback(result)
            },
        )
    }
    PrescriptionDoseSheet(
        visible = showPrescriptions,
        viewModel = prescriptionViewModel,
        onDismiss = { showPrescriptions = false },
        onManage = {
            showPrescriptions = false
            onNavigate(Routes.PRESCRIPTIONS)
        },
        onSelect = { name ->
            // 退出动画期间仍可能收到点击，只处理本次打开后的第一次选择。
            if (showPrescriptions) {
                showPrescriptions = false
                prescriptionViewModel.addToDoseRecords(name, onResult = feedback)
            }
        },
    )
    PrescriptionRepeatDialog(prescriptionViewModel, feedback)

    actionTarget?.let { entry ->
        val origin = jsonData.doseOrigins[entry.id]
        val group = if (origin == null) emptyList() else jsonData.entries.filter {
            it.type == "DOSE" && jsonData.doseOrigins[it.id] == origin
        }
        val drug = state.drugIndex[entry.drugId]
        val draft = DoseDraft.from(entry, drug)
        RecordMenu(
            entry = entry, group = group,
            canRepeat = entry.type == "DOSE" && drug != null && draft.amount != null && !viewModel.saving,
            onNavigate = { actionTarget = null; onNavigate(it) },
            onRepeat = {
                actionTarget = null
                if (drug != null) {
                    viewModel.addCustomDose(drug, draft)
                    showDosingSheet = true
                }
            },
            onDelete = { actionTarget = null; pendingDelete = it },
            onDismiss = { actionTarget = null },
        )
    }
    pendingDelete?.let { records ->
        val batch = records.size > 1
        ConfirmDialog(
            title = if (batch) "撤销整组记录" else "删除记录",
            message = if (batch) "将移除同一次提交的 ${records.size} 条记录，包括后来修改过的条目。\n" +
                records.joinToString("、", limit = 8) { it.title }
            else "确认删除「${records.first().title}」这条记录吗？",
            confirmText = if (batch) "撤销整组" else "删除",
            onConfirm = {
                pendingDelete = null
                viewModel.removeRecords(records, feedback)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    EffectDetailSheet(
        name = effectSheetName,
        effectResult = state.effectResult,
        visible = showEffect,
        onDismiss = { showEffect = false },
        onShowMember = { member ->
            if (member != effectSheetName) effectSheetName = member
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EffectPanel(
    activeEffects: List<EffectEngine.EffectGroup>,
    onEffectClick: (String) -> Unit,
) {
    val groups = remember(activeEffects) {
        // 排序：效应包 > 单独效应；急性 > 慢性；重度 > 中度 > 轻度
        activeEffects
            .filter { !it.absorbedByPack }
            .sortedWith(
                compareByDescending<EffectEngine.EffectGroup> { it.isPack }
                    .thenBy { if (it.def?.urgency == EffectUrgency.ACUTE) 0 else 1 }
                    .thenByDescending { severityRank(it.severity) },
            )
    }
    if (groups.isEmpty()) {
        Text(
            text = "暂无活跃效应",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 5.dp, bottom = 5.dp),
        )
        return
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 11.dp, end = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        groups.forEach { group ->
            EffectChip(group = group, onClick = { onEffectClick(group.name) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EffectChip(
    group: EffectEngine.EffectGroup,
    onClick: () -> Unit,
) {
    val prefix = when {
        group.isPack -> "◆ "
        group.def?.valence == EffectValence.POSITIVE -> "↑ "
        group.def?.valence == EffectValence.NEGATIVE -> "↓ "
        else -> "+ "
    }
    // 急性效应闪烁；效应包同样需要闪烁提示（慢性展示的效应不闪）
    val isAcute = group.isPack ||
        (!group.displayChronic && group.def?.urgency == EffectUrgency.ACUTE)
    val (bg, fg) = effectGroupColors(group)
    Surface(
        // 微微圆角的矩形（不是全圆角胶囊）
        shape = RoundedCornerShape(8.dp),
        color = bg,
        contentColor = fg,
        modifier = Modifier
            .acutePulse(isAcute)
            .clickable { onClick() },
    ) {
        Text(
            text = prefix + group.name,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(7.dp),
        )
    }
}

private fun severityRank(severity: EffectSeverity): Int = when (severity) {
    EffectSeverity.SEVERE -> 3
    EffectSeverity.MODERATE -> 2
    EffectSeverity.MILD -> 1
}
