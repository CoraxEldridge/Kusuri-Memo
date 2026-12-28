package com.fangshen.manual.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.core.enzymeArrowsSuffix
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.data.LedgerResult
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.effectiveRoutes
import com.fangshen.manual.ui.common.DrugPickCard
import com.fangshen.manual.ui.entry.DateTimePickers
import com.fangshen.manual.ui.entry.DoseDraft
import com.fangshen.manual.core.Drink
import com.fangshen.manual.core.isEthanol
import com.fangshen.manual.ui.entry.DoseFields
import com.fangshen.manual.ui.entry.DrinkFields

@Composable
internal fun DrinkDialog(
    viewModel: HomeViewModel,
    onDismiss: () -> Unit,
    onRecorded: (LedgerResult) -> Unit,
) {
    var drink by remember { mutableStateOf(Drink()) }
    var time by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val saving = viewModel.saving
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("记录饮酒") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("今日は何を飲む？ ビール、ハイボール、それともシャンパン？", style = MaterialTheme.typography.bodyMedium)
                DrinkFields(drink) { drink = it; error = null }
                Text("饮酒时间  ${time?.let { formatEventTime(it) } ?: "现在"}")
                DateTimePickers(time ?: System.currentTimeMillis()) { time = it; error = null }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && drink.grams != null,
                onClick = {
                    viewModel.recordDrink(drink, time) { result ->
                        if (result.change != null) onRecorded(result) else error = result.message
                    }
                },
            ) { Text(if (saving) "保存中…" else "保存记录") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") } },
    )
}

private enum class DrugFilter(val label: String) { ALL("全部药物"), RECENT("最近服用"), FAVORITE("收藏") }

internal fun recentDrugs(entries: List<EntryEntity>, index: Map<String, DrugInfo>, now: Long): List<DrugInfo> =
    entries.asSequence().filter { it.type == "DOSE" && it.eventTime <= now }
        .mapNotNull { index[it.drugId] }.filterNot { it.hiddenFromCatalog }
        .distinctBy { it.id }.take(20).toList()

private data class EditDose(val drug: DrugInfo, val item: QueueItem? = null)

@Composable
fun DosingSheet(
    viewModel: HomeViewModel,
    visible: Boolean,
    favorites: Set<String>,
    onDismiss: () -> Unit,
    onRecorded: (LedgerResult) -> Unit,
) {
    BottomModalPanel(visible = visible, onDismiss = onDismiss) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val queue = viewModel.doseQueue.toList()
        var query by remember { mutableStateOf("") }
        var filter by remember { mutableStateOf(DrugFilter.ALL) }
        var editing by remember { mutableStateOf<EditDose?>(null) }
        var chooseTime by remember { mutableStateOf(false) }
        val listState = rememberLazyListState()
        val queueState = rememberLazyListState()
        val maxQueueHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp / 4).dp
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        val recent = remember(state.entries, state.drugIndex, state.now) {
            recentDrugs(state.entries, state.drugIndex, state.now)
        }
        val filtered = remember(state.drugs, recent, favorites, filter, query) {
            val source = when (filter) {
                DrugFilter.ALL -> state.drugs
                DrugFilter.RECENT -> recent
                DrugFilter.FAVORITE -> state.drugs.filter { it.id in favorites }
            }
            val key = query.trim()
            source.filter { drug ->
                !drug.hiddenFromCatalog && (key.isEmpty() || drug.name.contains(key, ignoreCase = true) ||
                    drug.subjectiveTags.any { it.contains(key, ignoreCase = true) })
            }
        }
        LaunchedEffect(filter, query) { listState.scrollToItem(0) }
        var previousSize by remember { mutableIntStateOf(queue.size) }
        LaunchedEffect(queue.size) {
            val appended = queue.size > previousSize
            previousSize = queue.size
            if (appended) {
                withFrameNanos { } // 等新行进入布局后再判断是否需要滚动
                val layout = queueState.layoutInfo
                val last = layout.visibleItemsInfo.lastOrNull()
                if (!queueState.isScrollInProgress &&
                    (last?.key != queue.last().id || last.offset + last.size > layout.viewportEndOffset)
                ) {
                    queueState.animateScrollToItem(queue.lastIndex)
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("服药", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = { chooseTime = true }, enabled = !viewModel.saving) {
                        Icon(Icons.Rounded.Schedule, contentDescription = "设置服药时间", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(viewModel.recordTime?.let { formatEventTime(it) } ?: "现在")
                    }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("搜索药名或分类") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除搜索")
                        }
                    },
                    singleLine = true, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrugFilter.entries.forEach { option ->
                        FilterChip(selected = option == filter, onClick = { filter = option },
                            label = { Text(option.label) })
                    }
                }
                LazyColumn(Modifier.fillMaxWidth().weight(1.4f), state = listState) {
                    if (filtered.isEmpty()) item {
                        val hint = when {
                            query.isNotBlank() -> "当前分类下没有匹配的药物"
                            filter == DrugFilter.FAVORITE -> "点击药物旁的星标即可收藏"
                            filter == DrugFilter.RECENT -> "记录服药后，最近服用的药物会显示在这里"
                            else -> "暂无可选药物"
                        }
                        Text(hint, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(filtered, key = { it.id }) { drug ->
                        DrugPickCard(
                            drug = drug,
                            favorite = drug.id in favorites,
                            onFavorite = { viewModel.toggleFavorite(drug.id) },
                            onClick = {
                                focus.clearFocus()
                                if (!drug.isEthanol && drug.tabletDose?.signum() == 1) viewModel.takeTablet(drug)
                                else editing = EditDose(drug)
                            },
                            onLongClick = { focus.clearFocus(); editing = EditDose(drug) },
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(top = 4.dp))
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("待服用（${queue.size}）", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (queue.isNotEmpty()) {
                        Text("点药名调整剂量", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = viewModel::clearQueue, enabled = !viewModel.saving) { Text("清空") }
                    } else {
                        Text("点击加一片，长按自定义", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp))
                    }
                }
                val drugs = remember(queue, state.drugIndex) { queue.mapNotNull { state.drugIndex[it.drugId] } }
                LazyColumn(
                    Modifier.fillMaxWidth().animateContentSize(tween(150)).heightIn(max = maxQueueHeight),
                    state = queueState,
                ) {
                    items(queue, key = { it.id }) { item ->
                        Box(Modifier.animateItem(placementSpec = tween(160))) {
                            val drug = state.drugIndex[item.drugId]
                            if (drug == null) {
                                TextButton(onClick = { viewModel.removeQueueItem(item) }) { Text("药物已移除，点击清除此项") }
                            } else {
                                QueueRow(item, drug, enzymeArrowsSuffix(drug, drugs),
                                    enabled = !viewModel.saving, onEdit = { editing = EditDose(drug, item) },
                                    onAdjust = { viewModel.adjustTablets(item, it) },
                                    onRemove = { viewModel.removeQueueItem(item) })
                            }
                        }
                    }
                }
                viewModel.queueError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = { viewModel.confirmQueue(onRecorded) },
                    enabled = visible && !viewModel.saving && queue.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                ) {
                    Text(when {
                        viewModel.saving -> "正在保存…"
                        viewModel.recordTime != null -> "确认补录（${queue.size} 条）"
                        else -> "确认服用（${queue.size} 条）"
                    })
                }
            }
        }

        if (chooseTime) {
            var time by remember { mutableLongStateOf(viewModel.recordTime ?: System.currentTimeMillis()) }
            AlertDialog(
                onDismissRequest = { chooseTime = false },
                title = { Text("本次服药时间") },
                text = {
                    Column {
                        Text(formatEventTime(time))
                        DateTimePickers(time) { time = it }
                        if (time > System.currentTimeMillis()) {
                            Text("补录时间不能晚于现在", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = time <= System.currentTimeMillis(), onClick = {
                        viewModel.selectRecordTime(time)
                        chooseTime = false
                    }) { Text("使用此时间") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.selectRecordTime(null); chooseTime = false }) { Text("改为现在") }
                },
            )
        }
        editing?.let { (drug, item) ->
            var draft by remember(drug, item) {
                mutableStateOf(item?.toDraft(drug) ?: DoseDraft("", drug.doseUnit, drug.effectiveRoutes().first(),
                    drink = if (drug.isEthanol) Drink() else null))
            }
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text(drug.name) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        DoseFields(draft, drug) { draft = it }
                    }
                },
                confirmButton = {
                    TextButton(enabled = draft.amount != null && !viewModel.saving, onClick = {
                        if (item == null) viewModel.addCustomDose(drug, draft)
                        else viewModel.replaceDose(item, draft)
                        editing = null
                    }) { Text(if (item == null) "加入待服用" else "保存修改") }
                },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } },
            )
        }
    }
}

@Composable
private fun QueueRow(
    item: QueueItem,
    drug: DrugInfo,
    suffix: String,
    enabled: Boolean,
    onEdit: () -> Unit,
    onAdjust: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val draft = item.toDraft(drug)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable(enabled = enabled, onClickLabel = "修改剂量和给药途径", onClick = onEdit)
            .padding(vertical = 8.dp)) {
            Text(drug.name + suffix, style = MaterialTheme.typography.titleSmall)
            val label = draft.drink?.label ?: "${draft.text} ${draft.unit.shortLabel}"
            Text("$label · ${draft.route.label}", style = MaterialTheme.typography.bodySmall)
        }
        if (item.customAmount == null) {
            IconButton(onClick = { onAdjust(-1) }, enabled = enabled && item.tablets > 1) {
                Icon(Icons.Rounded.Remove, contentDescription = "减少一片")
            }
            Text("${item.tablets} 片", modifier = Modifier.animateContentSize(tween(120)))
            IconButton(onClick = { onAdjust(1) }, enabled = enabled) {
                Icon(Icons.Rounded.Add, contentDescription = "增加一片")
            }
        } else {
            IconButton(onClick = onEdit, enabled = enabled) { Icon(Icons.Rounded.Edit, contentDescription = "修改剂量") }
        }
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(Icons.Rounded.Close, contentDescription = "移除${drug.name}")
        }
    }
}
