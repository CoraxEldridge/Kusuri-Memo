package com.fangshen.manual.ui.entry

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.convertDose
import com.fangshen.manual.core.formatDoseBD
import com.fangshen.manual.core.positiveDose
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.Route
import com.fangshen.manual.model.effectiveRoutes

data class DoseDraft(val text: String, val unit: DoseUnit, val route: Route) {
    val amount get() = positiveDose(text)

    companion object {
        fun from(entry: EntryEntity, drug: DrugInfo?) = DoseDraft(
            entry.doseAmount.orEmpty(),
            entry.doseUnit?.let { DoseUnit.fromName(it) } ?: drug?.doseUnit ?: DoseUnit.MG,
            entry.route?.let { Route.fromName(it) } ?: drug?.effectiveRoutes()?.first() ?: Route.ORAL,
        )
    }
}

/** 队列和台账共用输入与校验。保留历史途径，即便药库后来修改了途径列表。 */
@Composable
internal fun DoseFields(draft: DoseDraft, drug: DrugInfo?, onChange: (DoseDraft) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val routes = remember(drug) { (drug?.effectiveRoutes().orEmpty() + draft.route).distinct() }
    val amount = draft.amount
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = draft.text,
            onValueChange = { onChange(draft.copy(text = it)) },
            label = { Text("剂量（${draft.unit.shortLabel}）") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = draft.text.isNotBlank() && amount == null,
            supportingText = {
                if (amount != null && drug != null && draft.unit != drug.doseUnit) {
                    Text("相当于 ${formatDoseBD(amount.convertDose(draft.unit, drug.doseUnit))} ${drug.doseUnit.shortLabel}")
                } else Text("请输入大于 0 的数字")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DoseUnit.entries.forEach { unit ->
                FilterChip(
                    selected = draft.unit == unit,
                    onClick = { onChange(draft.copy(unit = unit)) },
                    label = { Text(unit.shortLabel) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("给药途径", modifier = Modifier.weight(1f))
            Box {
                TextButton(onClick = { expanded = true }) {
                    Text(draft.route.label)
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    routes.forEach { route ->
                        DropdownMenuItem(text = { Text(route.label) }, onClick = {
                            onChange(draft.copy(route = route))
                            expanded = false
                        })
                    }
                }
            }
        }
    }
}
