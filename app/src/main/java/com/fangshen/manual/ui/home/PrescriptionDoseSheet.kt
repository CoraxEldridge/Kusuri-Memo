package com.fangshen.manual.ui.home

import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.prescription.PrescriptionHeading
import com.fangshen.manual.ui.prescription.PrescriptionListViewModel
import com.fangshen.manual.ui.prescription.RxDrugRow
import ui.feice.mochi.basic.MochiSurface

@Composable
internal fun PrescriptionDoseSheet(
    visible: Boolean,
    viewModel: PrescriptionListViewModel,
    onDismiss: () -> Unit,
    onManage: () -> Unit,
    onSelect: (String) -> Unit,
) {
    BottomModalPanel(visible = visible, onDismiss = onDismiss) {
        val prescriptions by viewModel.items.collectAsStateWithLifecycle()
        val loading by viewModel.loading.collectAsStateWithLifecycle()
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(tween(if (mochiReduceMotion()) 0 else 180))
                .heightIn(min = 164.dp, max = (LocalConfiguration.current.screenHeightDp * 3 / 4).dp),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("按处方服药", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    MemoButton(onClick = onManage, enabled = visible) { Text("管理处方") }
                }
                Text(
                    text = when {
                        loading -> "正在读取处方…"
                        prescriptions.isEmpty() -> "还没有处方。点击「管理处方」后，使用加号新建处方。"
                        else -> "点击处方，按所列剂量记入当前时间的服药记录。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
                if (!loading && prescriptions.isNotEmpty()) {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(prescriptions, key = { it.displayName }) { prescription ->
                            MochiSurface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                onClick = { onSelect(prescription.displayName) },
                                enabled = visible && prescription.rows.any { it.recordable },
                                modifier = (if (mochiReduceMotion()) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().animateItem(placementSpec = tween(180))),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PrescriptionHeading(prescription) { viewModel.togglePin(prescription.displayName) }
                                    if (prescription.rows.isEmpty()) {
                                        Text("没有可读取的药物，请在「管理处方」中检查。")
                                    }
                                    prescription.rows.forEach { row ->
                                        RxDrugRow(row)
                                        if (!row.recordable) {
                                            Text("药名或剂量无效，此项不会记录", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
