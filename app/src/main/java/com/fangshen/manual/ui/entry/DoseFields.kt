package com.fangshen.manual.ui.entry

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoField
import ui.feice.mochi.basic.MochiPopoverBox
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.Drink
import com.fangshen.manual.core.convertDose
import com.fangshen.manual.core.drink
import com.fangshen.manual.core.formatDoseBD
import com.fangshen.manual.core.positiveDose
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.Route
import com.fangshen.manual.model.effectiveRoutes
import com.fangshen.manual.ui.components.MemoTextButton
import ui.feice.mochi.basic.MochiChip

data class DoseDraft(val text: String, val unit: DoseUnit, val route: Route, val drink: Drink? = null) {
    val amount get() = if (drink != null) drink.grams else positiveDose(text)

    companion object {
        fun from(entry: EntryEntity, drug: DrugInfo?) = DoseDraft(
            entry.doseAmount.orEmpty(),
            entry.doseUnit?.let { DoseUnit.fromName(it) } ?: drug?.doseUnit ?: DoseUnit.MG,
            entry.route?.let { Route.fromName(it) } ?: drug?.effectiveRoutes()?.first() ?: Route.ORAL,
            entry.drink(),
        )
    }
}

@Composable
internal fun DrinkFields(drink: Drink, onChange: (Drink) -> Unit) {
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    MemoField(
        value = drink.ml,
        onValueChange = { onChange(drink.copy(ml = it.replace(',', '.'))) },
        label = "饮用量（mL）",
        placeholder = "实际喝下的饮品体积",
        keyboardOptions = keyboard, singleLine = true,
        isError = drink.ml.isNotEmpty() && drink.volume == null,
        modifier = Modifier.fillMaxWidth(),
    )
    MemoField(
        value = drink.abv,
        onValueChange = { onChange(drink.copy(abv = it.replace(',', '.'))) },
        label = "酒精度（% vol）",
        placeholder = "例如 5% vol 填 5",
        keyboardOptions = keyboard, singleLine = true,
        isError = drink.abv.isNotEmpty() && drink.percent == null,
        modifier = Modifier.fillMaxWidth(),
    )
    val grams = drink.grams
    Text(when {
        grams != null -> "折合纯乙醇约 ${formatDoseBD(grams)} g"
        drink.ml.isNotEmpty() && drink.volume == null -> "饮用量须大于 0"
        drink.abv.isNotEmpty() && drink.percent == null -> "酒精度须大于 0 且不超过 100"
        else -> "请填写饮用量和瓶身标注的酒精度"
    }, style = MochiTheme.textStyles.bodyMedium)
}

/** 队列和台账共用输入与校验。保留历史途径，即便药库后来修改了途径列表。 */
@Composable
internal fun DoseFields(draft: DoseDraft, drug: DrugInfo?, onChange: (DoseDraft) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val routes = remember(drug) { (drug?.effectiveRoutes().orEmpty() + draft.route).distinct() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (draft.drink != null) {
            DrinkFields(draft.drink) { onChange(draft.copy(drink = it)) }
        } else MassFields(draft, drug, onChange)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("给药途径", modifier = Modifier.weight(1f))
            Box {
                MochiPopoverBox(expanded = expanded, onExpandedChange = { expanded = it }, popover = {
                    routes.forEach { route ->
                        MemoTextButton(onClick = {
                            onChange(draft.copy(route = route))
                            expanded = false
                        }, modifier = Modifier.fillMaxWidth()) { Text(route.label) }
                    }
                }) {
                    MemoTextButton(onClick = { expanded = true }) {
                        Text(draft.route.label)
                        MochiLucideIcon("chevron-down", contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun MassFields(draft: DoseDraft, drug: DrugInfo?, onChange: (DoseDraft) -> Unit) {
    val amount = draft.amount
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MemoField(
            value = draft.text,
            onValueChange = { onChange(draft.copy(text = it)) },
            label = "剂量（${draft.unit.shortLabel}）",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = draft.text.isNotBlank() && amount == null,
            supportingText = {
                if (amount != null && drug != null && draft.unit != drug.doseUnit) {
                    Text("相当于 ${formatDoseBD(amount.convertDose(draft.unit, drug.doseUnit))} ${drug.doseUnit.shortLabel}")
                } else if (amount == null) Text("请输入大于 0 的数字")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DoseUnit.entries.forEach { unit ->
                MochiChip(
                    selected = draft.unit == unit,
                    onClick = { onChange(draft.copy(unit = unit)) },
                    label = unit.shortLabel,
                )
            }
        }
    }
}
