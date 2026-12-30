package com.fangshen.manual.ui.drug

import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.basic.MochiToastHost
import com.fangshen.manual.ui.components.MemoPage
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import com.fangshen.manual.ui.components.ConfirmDialog
import ui.feice.mochi.list.LocalMochiSegmentedLists
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.SubjectiveTagColors
import com.fangshen.manual.ui.common.DrugSearch
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoDialog
import com.fangshen.manual.ui.components.MemoFab
import com.fangshen.manual.ui.components.Tag
import com.fangshen.manual.ui.navigation.Routes
import com.fangshen.manual.ui.theme.drugMarkerColor
import com.fangshen.manual.util.LongCapture
import ui.feice.mochi.basic.MochiSurface

/** 未归类（没有主观标签的药物）的分组名 */
private const val UNGROUPED = "未分类"

/** 未分类分组的小竖条颜色（灰色：表示没有主观标签，区别于“不在表中”的黑色） */
private val UngroupedGray = Color(0xFFB8B3C4)

@Composable
fun DrugListScreen(
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: DrugListViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast = rememberMochiToastState()
    // 长按选中的药物（弹操作对话框）
    var pendingDelete by remember { mutableStateOf<DrugInfo?>(null) }
    var actionTarget by remember { mutableStateOf<DrugInfo?>(null) }

    MemoPage(
        toastHost = { MochiToastHost(toast) },
        containerColor = MochiTheme.colorScheme.background,
        topBar = {
            MemoTitleBar(
                title = "药物管理",
                navigationIcon = { MemoBackButton(onClick = onBack) },
            )
        },
        floatingActionButton = {
            MemoFab(
                onClick = { onNavigate(Routes.drugEdit("new")) },
            ) {
                MochiLucideIcon("plus", contentDescription = "添加药物")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            DrugSearch(state.query, viewModel::setQuery, Modifier.fillMaxWidth())
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(state.query) { listState.scrollToItem(0) }
            if (state.visible.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                ) {
                    Text(
                        text = "没有匹配的药物",
                        style = MochiTheme.textStyles.bodyMedium,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // 按第一个主观标签分组：内置标签按固定顺序，其余按名称，无标签归入“未分类”
            val groups = remember(state.visible) { groupByFirstTag(state.visible) }
            LazyColumn(
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                groups.forEach { group ->
                    item(key = "header_" + group.label) { TagGroupHeader(group) }
                    items(items = group.drugs, key = { it.id }) { drug ->
                        DrugRow(
                            drug = drug,
                            onClick = { onNavigate(Routes.drugDetail(drug.id)) },
                            onLongClick = { actionTarget = drug },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { drug ->
        ConfirmDialog(
            title = "删除药物",
            message = "确认删除「${drug.name}」吗？",
            confirmText = "删除",
            destructive = true,
            onConfirm = { viewModel.deleteDrug(drug) { } },
            onDismiss = { pendingDelete = null },
        )
    }
    actionTarget?.let { drug ->
        DrugActionDialog(
            drug = drug,
            onEdit = {
                actionTarget = null
                onNavigate(Routes.drugEdit(drug.id))
            },
            onShare = {
                actionTarget = null
                viewModel.shareDrugJson(drug)
            },
            onScreenshot = {
                actionTarget = null
                val target = drug
                LongCapture.capture(context, "药物_" + target.name, onDone = { toast.show(if (it) "已保存到相册" else "截图失败，请重试") }) {
                    DrugDetailContent(target)
                }
            },
            onDelete = {
                actionTarget = null
                pendingDelete = drug
            },
            onDismiss = { actionTarget = null },
        )
    }
}

@Composable
private fun DrugActionDialog(
    drug: DrugInfo,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onScreenshot: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    MemoDialog(
        onDismissRequest = onDismiss,
        title = drug.name,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 内置药物不支持编辑/删除
                if (!drug.isBuiltin) {
                    MemoButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "编辑",
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        )
                    }
                    MemoButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                        Text("删除", color = MochiTheme.colorScheme.error)
                    }
                } else {
                    Text(
                        text = "内置药物，不支持编辑与删除",
                        style = MochiTheme.textStyles.bodySmall,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                MemoButton(onClick = onScreenshot, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "截图保存到相册",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    )
                }
                MemoButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "分享为 .json",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    )
                }
            }
        },
        actions = listOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = onDismiss),
        ),
    )
}

/** 分组：标签、颜色、组内药物 */
private data class TagGroup(
    val label: String,
    val color: Color,
    val drugs: List<DrugInfo>,
)

private fun groupByFirstTag(drugs: List<DrugInfo>): List<TagGroup> {
    val buckets = LinkedHashMap<String, MutableList<DrugInfo>>()
    for (drug in drugs) {
        val raw = drug.subjectiveTags.firstOrNull()
        val key = if (raw == null) UNGROUPED else SubjectiveTagColors.canonicalOf(raw)
        buckets.getOrPut(key) { mutableListOf() } += drug
    }
    val known = SubjectiveTagColors.BUILT_IN_ORDER.filter { buckets.containsKey(it) }
    val others = buckets.keys
        .filter { it != UNGROUPED && it !in SubjectiveTagColors.BUILT_IN_ORDER }
        .sorted()
    val order = known + others + (if (buckets.containsKey(UNGROUPED)) listOf(UNGROUPED) else emptyList())
    return order.map { label ->
        TagGroup(
            label = label,
            color = if (label == UNGROUPED) UngroupedGray else Color(SubjectiveTagColors.colorOf(label)),
            drugs = buckets[label]!!,
        )
    }
}

@Composable
private fun TagGroupHeader(group: TagGroup) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .width(4.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(drugMarkerColor(group.color)),
        )
        Text(
            text = group.label,
            style = MochiTheme.textStyles.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MochiTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun DrugRow(drug: DrugInfo, onClick: () -> Unit, onLongClick: () -> Unit) {
    MochiSurface(
        color = MochiDefaults.groupedContainer(),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
        ) {
            MochiListRow(
                title = drug.name,
                value = drug.managementClass.label,
                // 分段列表会给 Symbol 自动加圆底，分类色条直接使用自绘内容。
                leadingStyle = if (LocalMochiSegmentedLists.current) MochiListLeadingStyle.Tile else MochiListLeadingStyle.Symbol,
                leading = {
                    Box(Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp))
                        .background(drugMarkerColor(Color(SubjectiveTagColors.colorOf(drug)))))
                },
            )
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                drug.subjectiveTags.forEach { Tag(it, color = SubjectiveTagYellow) }
                drug.effectTags.forEach { Tag(it, color = EffectTagBlue) }
                if (drug.moleculeTag.isNotBlank()) {
                    Tag(drug.moleculeTag, color = MoleculeTagPink)
                }
            }
            Text(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = "半衰期 ${drug.halfLifeHours} 小时 · 生物利用度 ${drug.bioavailabilityPct}% · " +
                    "${drug.route.label}给药",
                style = MochiTheme.textStyles.bodySmall,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

