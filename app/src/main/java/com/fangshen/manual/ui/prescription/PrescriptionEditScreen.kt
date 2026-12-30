package com.fangshen.manual.ui.prescription

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.basic.MochiToastHost
import com.fangshen.manual.ui.components.MemoPage
import ui.feice.mochi.basic.MochiRemovableChip
import com.fangshen.manual.ui.components.MemoField
import com.fangshen.manual.ui.components.MemoTitleBar
import com.fangshen.manual.ui.components.MemoBackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.model.Prescription
import com.fangshen.manual.model.PrescriptionDrug
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoTextButton
import com.fangshen.manual.util.LongCapture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrescriptionEditScreen(
    displayName: String,
    onBack: () -> Unit,
    viewModel: PrescriptionEditViewModel,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast = rememberMochiToastState()
    val captureScope = rememberCoroutineScope()
    var showPicker by remember { mutableStateOf(false) }
    val catalog by (context.applicationContext as FangShenApplication)
        .drugRepository.drugs
        .collectAsStateWithLifecycle(emptyList())
    val visibleCount = remember(catalog) { catalog.count { !it.hiddenFromCatalog } }
    var indText by remember { mutableStateOf("") }

    MemoPage(
        toastHost = { MochiToastHost(toast) },
        containerColor = MochiTheme.colorScheme.background,
        topBar = {
            MemoTitleBar(
                title = if (form.name.isEmpty() && form.displayName.isEmpty()) "新处方"
                        else form.name.ifEmpty { displayName },
                navigationIcon = { MemoBackButton(onClick = onBack) },
                actions = {
                    MemoIconButton(onClick = {
                        captureScope.launch {
                            val parsed = Prescription(
                                name = form.name.ifEmpty { displayName },
                                drugs = form.drugs
                                    .filter { it.name.isNotBlank() }
                                    .map { PrescriptionDrug(it.name, it.dose) },
                                indications = form.indications,
                            )
                            val catalog = (context.applicationContext as FangShenApplication)
                                .drugRepository.drugs.first()
                            val shot = buildShotData(catalog, parsed)
                            LongCapture.capture(context, "处方_" + shot.name, onDone = { toast.show(if (it) "已保存到相册" else "截图失败，请重试") }) {
                                PrescriptionForCapture(shot)
                            }
                        }
                    }) {
                        MochiLucideIcon("camera", contentDescription = "保存到相册")
                    }
                },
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

            SectionTitle("处方名称")
            MemoField(
                value = form.name,
                onValueChange = { v -> viewModel.update { it.copy(name = v) } },
                label = "例如：加州火箭燃料、氟奥合剂",
                singleLine = true,
                isError = form.name.isBlank(),
                supportingText = { if (form.name.isBlank()) Text("必填") },
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("药物组合（${form.drugs.size}）")
            form.drugs.forEachIndexed { index, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MemoField(
                        value = row.name,
                        onValueChange = { v -> viewModel.update { f ->
                            f.copy(drugs = f.drugs.toMutableList().also { it[index] = it[index].copy(name = v) })
                        } },
                        label = "药物名称",
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                    MemoField(
                        value = row.dose,
                        onValueChange = { v -> viewModel.update { f ->
                            f.copy(drugs = f.drugs.toMutableList().also { it[index] = it[index].copy(dose = v) })
                        } },
                        label = "剂量",
                        singleLine = true,
                        placeholder = "如 50 mg",
                        isError = parsePrescriptionDose(row.dose) == null,
                        supportingText = if (parsePrescriptionDose(row.dose) == null) {
                            { Text("请填写单个正数，可带单位") }
                        } else null,
                        modifier = Modifier.weight(1f),
                    )
                    MemoIconButton(onClick = { viewModel.removeDrug(index) }) {
                        MochiLucideIcon("x", contentDescription = "删除该药物")
                    }
                }
            }
            MemoButton(
                onClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                MochiLucideIcon(
                    "plus",
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp),
                )
                Text("从药库添加药物（共 $visibleCount 种，可搜索标签）")
            }

            SectionTitle("适应症")
            if (form.indications.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    form.indications.forEach { text ->
                        MochiRemovableChip(text, onRemove = { viewModel.removeIndication(text) })
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MemoField(
                    value = indText,
                    onValueChange = { indText = it },
                    label = "添加适应症",
                    singleLine = true,
                    placeholder = "如 双相情感障碍",
                    modifier = Modifier.weight(1f),
                )
                MemoTextButton(onClick = {
                    viewModel.addIndication(indText)
                    indText = ""
                }) { Text("添加") }
            }

            SectionTitle("效果与相互作用")
            AnalysisCard(analysis)

            Spacer(Modifier.height(4.dp))
            MemoButton(
                primary = true,
                onClick = { viewModel.save(onBack) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("保存") }
            MemoButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("取消") }
            Spacer(Modifier.padding(bottom = 24.dp))
        }
    }
    DrugPickerSheet(
        visible = showPicker,
        onDismiss = { showPicker = false },
        onPick = { name, dose ->
            if (showPicker) {
                showPicker = false
                viewModel.addDrug(name, dose)
            }
        },
    )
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
