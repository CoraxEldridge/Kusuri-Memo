package com.fangshen.manual.ui.drug

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoPage
import ui.feice.mochi.basic.MochiRemovableChip
import com.fangshen.manual.ui.components.MemoField
import ui.feice.mochi.basic.MochiPopoverBox
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.ManagementClass
import com.fangshen.manual.model.Neurotransmitters
import com.fangshen.manual.model.Route
import com.fangshen.manual.model.attributeLevelLabel
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoSwitch
import com.fangshen.manual.ui.components.MemoTextButton
import ui.feice.mochi.basic.MochiChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrugEditScreen(
    onBack: () -> Unit,
    viewModel: DrugEditViewModel,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    var tagText by remember { mutableStateOf("") }

    MemoPage(
        containerColor = MochiTheme.colorScheme.background,
        topBar = {
            MemoTitleBar(
                title = if (form.id == 0L) "添加药物" else "编辑药物",
                navigationIcon = { MemoBackButton(onClick = onBack) },
            )
        },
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

            MemoField(
                value = form.name,
                onValueChange = { v -> viewModel.update { it.copy(name = v) } },
                label = "名称",
                singleLine = true,
                isError = form.name.isBlank(),
                supportingText = { if (form.name.isBlank()) Text("必填") },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MemoField(
                    value = form.tabletDose,
                    onValueChange = { v -> viewModel.update { it.copy(tabletDose = v) } },
                    label = "规格剂量",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                EnumDropdown(
                    label = "单位",
                    selected = form.doseUnit,
                    options = DoseUnit.entries.map { it.name to it.label },
                    onSelected = { v -> viewModel.update { it.copy(doseUnit = v) } },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EnumDropdown(
                    label = "监督管理分类",
                    selected = form.managementClass,
                    options = ManagementClass.entries.map { it.name to it.label },
                    onSelected = { v -> viewModel.update { it.copy(managementClass = v) } },
                    modifier = Modifier.weight(1f),
                )
                EnumDropdown(
                    label = "给药途径",
                    selected = form.route,
                    options = Route.entries.map { it.name to it.label },
                    onSelected = { v -> viewModel.update { it.copy(route = v) } },
                    modifier = Modifier.weight(1f),
                )
            }

            MemoField(
                value = form.moleculeTag,
                onValueChange = { v -> viewModel.update { it.copy(moleculeTag = v) } },
                label = "分子标签",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MemoField(
                    value = form.halfLifeHours,
                    onValueChange = { v -> viewModel.update { it.copy(halfLifeHours = v) } },
                    label = "消除半衰期（小时）",
                    singleLine = true,
                    isError = form.halfLifeHours.toDoubleOrNull()?.let { it <= 0 } != false,
                    modifier = Modifier.weight(1f),
                )
                MemoField(
                    value = form.bioavailabilityPct,
                    onValueChange = { v -> viewModel.update { it.copy(bioavailabilityPct = v) } },
                    label = "生物利用度（%）",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            MemoField(
                value = form.tmaxHours,
                onValueChange = { v -> viewModel.update { it.copy(tmaxHours = v) } },
                label = "达峰时间（小时，可留空）",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            ChipListEditor(
                title = "主观标签",
                chips = form.subjectiveTags,
                onRemove = { tag -> viewModel.update { it.copy(subjectiveTags = it.subjectiveTags - tag) } },
                onAdd = { tag -> viewModel.update { it.copy(subjectiveTags = it.subjectiveTags + tag) } },
            )
            ChipListEditor(
                title = "效果标签",
                chips = form.effectTags,
                onRemove = { tag -> viewModel.update { it.copy(effectTags = it.effectTags - tag) } },
                onAdd = { tag -> viewModel.update { it.copy(effectTags = it.effectTags + tag) } },
            )

            SectionTitle("简介与给药")

            MemoField(
                value = form.description,
                onValueChange = { v -> viewModel.update { it.copy(description = v) } },
                label = "简介（通俗描述）",
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )

            // 多途径：首发途径为短按默认
            Text("支持的给药途径（首个为短按默认）", style = MochiTheme.textStyles.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val currentRoutes = form.routes.ifEmpty { listOf(form.route) }
                Route.entries.forEach { r ->
                    MochiChip(
                        selected = r.name in currentRoutes,
                        onClick = {
                            viewModel.update { f ->
                                val list = currentRoutes.toMutableList()
                                if (r.name in list) list.remove(r.name) else list.add(r.name)
                                f.copy(
                                    routes = list,
                                    route = if (list.isNotEmpty()) list.first() else f.route,
                                )
                            }
                        },
                        label = r.label,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                MemoSwitch(
                    label = "成瘾性",
                    checked = form.addictive,
                    onCheckedChange = { v -> viewModel.update { it.copy(addictive = v) } },
                )
                Text("有成瘾性（开启成瘾游标线与剂量折算）")
            }
            if (form.addictive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MemoField(
                        value = form.addictionRatePerHour,
                        onValueChange = { v -> viewModel.update { it.copy(addictionRatePerHour = v) } },
                        label = "游标移动速度（每小时）",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    // 交叉耐药组：从"已有耐药组的药"里选一个，直接共享它的耐药组；
                    // 不再要求手填组名（v3.1）
                    var groupExpanded by remember { mutableStateOf(false) }
                    val groupLabel = form.shareCandidates.firstOrNull { it.second == form.toleranceGroup }?.first
                        ?: form.toleranceGroup.ifEmpty { "无（仅自身）" }
                    Box(modifier = Modifier.weight(1.4f)) {
                        MochiPopoverBox(expanded = groupExpanded, onExpandedChange = { groupExpanded = it }, popover = {
                            if (form.shareCandidates.isEmpty()) {
                                MemoTextButton(onClick = { groupExpanded = false }, modifier = Modifier.fillMaxWidth()) { Text("药库中暂无已声明耐药组的药") }
                            }
                            MemoTextButton(onClick = {
                                    viewModel.update { it.copy(toleranceGroup = "") }
                                    groupExpanded = false
                                }, modifier = Modifier.fillMaxWidth()) { Text("无（仅自身）") }
                            form.shareCandidates.forEach { (name, group) ->
                                MemoTextButton(onClick = {
                                        viewModel.update { it.copy(toleranceGroup = group) }
                                        groupExpanded = false
                                    }, modifier = Modifier.fillMaxWidth()) { Text("$name（共享「$group」）") }
                            }
                        }) {
                            MemoField(
                                value = groupLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = "交叉耐药组（共享谁的耐药性）",
                                singleLine = true,
                                trailingIcon = {
                                    MemoIconButton(onClick = { groupExpanded = !groupExpanded }) {
                                        MochiLucideIcon(
                                            name = "chevron-down",
                                            contentDescription = "选择共享耐药组的药",
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().clickable { groupExpanded = true },
                            )
                        }
                    }
                }
                MemoField(
                    value = form.withdrawalNote,
                    onValueChange = { v -> viewModel.update { it.copy(withdrawalNote = v) } },
                    label = "戒断反应（停药时会出现什么）",
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionTitle("活性代谢物")

            form.metabolites.forEachIndexed { index, row ->
                MemoCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        var metaExpanded by remember { mutableStateOf(false) }
                        Box {
                            MochiPopoverBox(expanded = metaExpanded, onExpandedChange = { metaExpanded = it }, popover = {
                                form.candidates.forEach { (key, name) ->
                                    MemoTextButton(onClick = {
                                            viewModel.update { it.copy(metabolites = it.metabolites.toMutableList().also { list -> list[index] = list[index].copy(key = key) }) }
                                            metaExpanded = false
                                        }, modifier = Modifier.fillMaxWidth()) { Text(name) }
                                }
                            }) {
                                MemoField(
                                    value = row.key,
                                    onValueChange = { v -> viewModel.update { it.copy(metabolites = it.metabolites.toMutableList().also { list -> list[index] = list[index].copy(key = v) }) } },
                                    label = "引用药物（内置键或 custom:id，可自定义）",
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                    trailingIcon = {
                                        MemoIconButton(onClick = { metaExpanded = true }) {
                                            MochiLucideIcon("chevron-down", contentDescription = "从药库选择")
                                        }
                                    },
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MemoField(
                                value = row.fmPct,
                                onValueChange = { v -> viewModel.update { it.copy(metabolites = it.metabolites.toMutableList().also { list -> list[index] = list[index].copy(fmPct = v) }) } },
                                label = "转化分数 fm%",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            MemoField(
                                value = row.potency,
                                onValueChange = { v -> viewModel.update { it.copy(metabolites = it.metabolites.toMutableList().also { list -> list[index] = list[index].copy(potency = v) }) } },
                                label = "相对效价",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            MemoField(
                                value = row.delayHours,
                                onValueChange = { v -> viewModel.update { it.copy(metabolites = it.metabolites.toMutableList().also { list -> list[index] = list[index].copy(delayHours = v) }) } },
                                label = "形成延迟(h，可空)",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        MemoTextButton(
                            onClick = { viewModel.update { it.copy(metabolites = it.metabolites.toMutableList().also { list -> list.removeAt(index) }) } },
                        ) { Text("移除该代谢物") }
                    }
                }
            }
            MemoTextButton(
                onClick = { viewModel.update { it.copy(metabolites = it.metabolites + MetaboliteRow()) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("+ 添加活性代谢物") }

            SectionTitle("展示属性")

            form.attributes.forEachIndexed { index, row ->
                MemoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MemoField(
                            value = row.name,
                            onValueChange = { v -> viewModel.update { it.copy(attributes = it.attributes.toMutableList().also { list -> list[index] = list[index].copy(name = v) }) } },
                            label = "属性名（如 抗抑郁）",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            var fromExpanded by remember { mutableStateOf(false) }
                            var toExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.weight(1f)) {
                                MochiPopoverBox(expanded = fromExpanded, onExpandedChange = { fromExpanded = it }, popover = {
                                    (-1..5).forEach { lv ->
                                        MemoTextButton(onClick = {
                                                viewModel.update { it.copy(attributes = it.attributes.toMutableList().also { list -> list[index] = list[index].copy(from = lv) }) }
                                                fromExpanded = false
                                            }, modifier = Modifier.fillMaxWidth()) { Text(attributeLevelLabel(lv)) }
                                    }
                                }) {
                                    MemoField(
                                        value = attributeLevelLabel(row.from),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = "下限",
                                        singleLine = true,
                                        trailingIcon = { MochiLucideIcon("chevron-down", contentDescription = null) },
                                        modifier = Modifier.fillMaxWidth().clickable { fromExpanded = true },
                                    )
                                }
                            }
                            Text("至")
                            Box(modifier = Modifier.weight(1f)) {
                                MochiPopoverBox(expanded = toExpanded, onExpandedChange = { toExpanded = it }, popover = {
                                    (-1..5).forEach { lv ->
                                        MemoTextButton(onClick = {
                                                viewModel.update { it.copy(attributes = it.attributes.toMutableList().also { list -> list[index] = list[index].copy(to = lv) }) }
                                                toExpanded = false
                                            }, modifier = Modifier.fillMaxWidth()) { Text(attributeLevelLabel(lv)) }
                                    }
                                }) {
                                    MemoField(
                                        value = attributeLevelLabel(row.to),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = "上限",
                                        singleLine = true,
                                        trailingIcon = { MochiLucideIcon("chevron-down", contentDescription = null) },
                                        modifier = Modifier.fillMaxWidth().clickable { toExpanded = true },
                                    )
                                }
                            }
                        }
                        MemoTextButton(
                            onClick = { viewModel.update { it.copy(attributes = it.attributes.toMutableList().also { list -> list.removeAt(index) }) } },
                        ) { Text("移除该属性") }
                    }
                }
            }
            MemoTextButton(
                onClick = { viewModel.update { it.copy(attributes = it.attributes + AttributeRow()) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("+ 添加展示属性") }

            SectionTitle("酶")
            ChipListEditor(
                title = "底物",
                chips = form.substrates,
                suggestions = Neurotransmitters.ENZYMES,
                onRemove = { tag -> viewModel.update { it.copy(substrates = it.substrates - tag) } },
                onAdd = { tag -> viewModel.update { it.copy(substrates = it.substrates + tag) } },
            )
            ChipListEditor(
                title = "抑制剂",
                chips = form.inhibitors,
                suggestions = Neurotransmitters.ENZYMES,
                onRemove = { tag -> viewModel.update { it.copy(inhibitors = it.inhibitors - tag) } },
                onAdd = { tag -> viewModel.update { it.copy(inhibitors = it.inhibitors + tag) } },
            )
            ChipListEditor(
                title = "诱导剂",
                chips = form.inducers,
                suggestions = Neurotransmitters.ENZYMES,
                onRemove = { tag -> viewModel.update { it.copy(inducers = it.inducers - tag) } },
                onAdd = { tag -> viewModel.update { it.copy(inducers = it.inducers + tag) } },
            )

            SectionTitle("效应线")
            form.rules.forEachIndexed { index, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MemoField(
                        value = row.threshold,
                        onValueChange = { v -> viewModel.update { f ->
                            f.copy(rules = f.rules.toMutableList().also { it[index] = it[index].copy(threshold = v) })
                        } },
                        label = "阈值",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    MemoField(
                        value = row.effectName,
                        onValueChange = { v -> viewModel.update { f ->
                            f.copy(rules = f.rules.toMutableList().also { it[index] = it[index].copy(effectName = v) })
                        } },
                        label = "效应名",
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                    MemoField(
                        value = row.weight,
                        onValueChange = { v -> viewModel.update { f ->
                            f.copy(rules = f.rules.toMutableList().also { it[index] = it[index].copy(weight = v) })
                        } },
                        label = "权重",
                        singleLine = true,
                        modifier = Modifier.weight(0.7f),
                    )
                    MemoIconButton(onClick = {
                        viewModel.update { f -> f.copy(rules = f.rules.toMutableList().also { it.removeAt(index) }) }
                    }) {
                        MochiLucideIcon("x", contentDescription = "删除规则")
                    }
                }
            }
            MemoTextButton(onClick = {
                viewModel.update { it.copy(rules = it.rules + DoseRuleRow()) }
            }) { Text("+ 添加效应线") }

            MemoButton(
                primary = true,
                onClick = {
                    viewModel.save(
                        onSuccess = { _ -> onBack() },
                        onError = { message -> viewModel.update { it.copy(error = message) } },
                    )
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
            androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MochiTheme.textStyles.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MochiTheme.colorScheme.primary,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipListEditor(
    title: String,
    chips: List<String>,
    suggestions: List<String> = emptyList(),
    onRemove: (String) -> Unit,
    onAdd: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MochiTheme.textStyles.labelLarge,
            color = MochiTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            chips.forEach { chip ->
                MochiRemovableChip(chip, onRemove = { onRemove(chip) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MemoField(
                value = text,
                onValueChange = { text = it },
                label = "新增$title",
                placeholder = "输入并添加",
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            MemoTextButton(onClick = {
                if (text.isNotBlank()) {
                    onAdd(text.trim())
                    text = ""
                }
            }) { Text("添加") }
        }
        if (suggestions.isNotEmpty() && chips.size < suggestions.size) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                suggestions.filter { it !in chips }.take(10).forEach { suggestion ->
                    MochiChip(suggestion, selected = false, onClick = { onAdd(suggestion) })
                }
            }
        }
    }
}

@Composable
private fun EnumDropdown(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val displayLabel = options.firstOrNull { it.first == selected }?.second ?: selected
    Box(
        modifier = modifier,
    ) {
        MochiPopoverBox(expanded = expanded, onExpandedChange = { expanded = it }, popover = {
            options.forEach { (key, text) ->
                MemoTextButton(onClick = {
                        onSelected(key)
                        expanded = false
                    }, modifier = Modifier.fillMaxWidth()) { Text(text) }
            }
        }) {
            MemoField(
                value = displayLabel,
                onValueChange = {},
                readOnly = true,
                label = label,
                singleLine = true,
                trailingIcon = {
                    MemoIconButton(onClick = { expanded = !expanded }) {
                        MochiLucideIcon(
                            name = if (expanded) "chevron-up"
                            else "chevron-down",
                            contentDescription = null,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().clickable { expanded = true },
            )
        }
    }
}
