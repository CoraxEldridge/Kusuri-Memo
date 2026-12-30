package com.fangshen.manual.ui.entry

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.list.MochiListDefaults
import com.fangshen.manual.ui.components.MemoPage
import com.fangshen.manual.ui.components.MemoField
import ui.feice.mochi.basic.MochiPopoverBox
import androidx.compose.foundation.clickable
import com.fangshen.manual.ui.components.MemoTimeDialog
import com.fangshen.manual.ui.components.MemoDateDialog
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.core.formatDose
import com.fangshen.manual.core.formatEventTime
import com.fangshen.manual.core.isEthanol
import com.fangshen.manual.model.Route
import com.fangshen.manual.ui.components.IconTextRow
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoCard
import com.fangshen.manual.ui.components.MemoTextButton

@Composable
fun DoseRecordScreen(
    onBack: () -> Unit,
    viewModel: DoseRecordViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDay by remember { mutableStateOf<Long?>(null) }

    ScaffoldContainer(title = "记录服药", onBack = onBack) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.error?.let { error ->
                Text(
                    text = error,
                    style = MochiTheme.textStyles.bodyMedium,
                    color = MochiTheme.colorScheme.error,
                )
            }
            val drugs = state.drugs.filter { !it.hiddenFromCatalog }
            val selected = drugs.firstOrNull { it.id == state.selectedDrugId }
            Box {
                var expanded by remember { mutableStateOf(false) }
                MochiPopoverBox(expanded = expanded, onExpandedChange = { expanded = it }, popover = {
                    drugs.forEach { drug ->
                        MemoTextButton(onClick = {
                                viewModel.selectDrug(drug.id)
                                expanded = false
                            }, modifier = Modifier.fillMaxWidth()) { Text(drug.name) }
                    }
                }) {
                    MemoField(
                        value = selected?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = "药物",
                        singleLine = true,
                        isError = state.selectedDrugId == null,
                        supportingText = { if (state.selectedDrugId == null) Text("必选") },
                        trailingIcon = {
                            MemoIconButton(onClick = { expanded = !expanded }) {
                                MochiLucideIcon("chevron-down", contentDescription = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { expanded = true },
                    )
                }
            }
            if (selected != null) {
                Text(
                    text = "分类：${selected.managementClass.label} · " +
                        (if (selected.isEthanol) "" else "单位：${selected.doseUnit.label} · ") +
                        "半衰期 ${selected.halfLifeHours} 小时",
                    style = MochiTheme.textStyles.bodySmall,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected?.isEthanol == true) {
                DrinkFields(state.drink, viewModel::setDrink)
            } else MemoField(
                value = state.amountText,
                onValueChange = viewModel::setAmount,
                label = "剂量（${selected?.doseUnit?.label ?: "单位"}）",
                singleLine = true,
                isError = state.amountText.toBigDecimalOrNull()?.let { it <= java.math.BigDecimal.ZERO } != false,
                supportingText = { Text("必填，须大于 0") },
                modifier = Modifier.fillMaxWidth(),
            )
            Box {
                var expanded by remember { mutableStateOf(false) }
                val route = Route.fromName(state.routeName)
                MochiPopoverBox(expanded = expanded, onExpandedChange = { expanded = it }, popover = {
                    Route.entries.forEach { r ->
                        MemoTextButton(onClick = {
                                viewModel.setRoute(r.name)
                                expanded = false
                            }, modifier = Modifier.fillMaxWidth()) { Text(r.label) }
                    }
                }) {
                    MemoField(
                        value = route.label,
                        onValueChange = {},
                        readOnly = true,
                        label = "给药途径",
                        singleLine = true,
                        trailingIcon = {
                            MemoIconButton(onClick = { expanded = !expanded }) {
                                MochiLucideIcon("chevron-down", contentDescription = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { expanded = true },
                    )
                }
            }
            MemoField(
                value = formatEventTime(state.eventTime),
                onValueChange = {},
                readOnly = true,
                label = "服药时间",
                singleLine = true,
                trailingIcon = {
                    MemoTextButton(onClick = { showDatePicker = true }) { Text("修改") }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.warnings.isNotEmpty()) {
                state.warnings.forEach { warning ->
                    MemoCard(
                        shape = RoundedCornerShape(20.dp),
                        colors = MochiListDefaults.colors(
                            container = MochiTheme.colorScheme.errorContainer,
                            content = MochiTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MochiLucideIcon("triangle-exclamation-point", contentDescription = null)
                                Text(
                                    text = "相互作用提示（${warning.kind.label}：${warning.enzyme}）",
                                    style = MochiTheme.textStyles.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            Text(
                                text = warning.message,
                                style = MochiTheme.textStyles.bodySmall,
                            )
                        }
                    }
                }
            }
            MemoButton(
                primary = true,
                onClick = { viewModel.save(onDone = onBack) },
                enabled = selected?.isEthanol != true || state.drink.grams != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存记录")
            }
            Text(
                text = "相互作用检查基于代谢酶的示意规则（抑制剂使共用酶的药物浓度升高、诱导剂使其降低、" +
                    "共用底物方向不明），并非完整药物相互作用数据库，只能作为提示。",
                style = MochiTheme.textStyles.bodySmall,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showDatePicker) {
        MemoDateDialog(state.eventTime, { showDatePicker = false }, "下一步") {
            pendingDay = it
            showDatePicker = false
        }
    }
    pendingDay?.let { day ->
        MemoTimeDialog(day, { pendingDay = null }) {
            viewModel.setTime(it)
            pendingDay = null
        }
    }
}

@Composable
private fun ScaffoldContainer(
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
