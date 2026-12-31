package com.fangshen.manual.classic.entry

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.fangshen.manual.core.Drink
import com.fangshen.manual.core.formatDoseBD

@Composable
internal fun DrinkFields(drink: Drink, onChange: (Drink) -> Unit) {
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    OutlinedTextField(
        value = drink.ml,
        onValueChange = { onChange(drink.copy(ml = it.replace(',', '.'))) },
        label = { Text("饮用量（mL）") },
        placeholder = { Text("实际喝下的饮品体积") },
        keyboardOptions = keyboard, singleLine = true,
        isError = drink.ml.isNotEmpty() && drink.volume == null,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = drink.abv,
        onValueChange = { onChange(drink.copy(abv = it.replace(',', '.'))) },
        label = { Text("酒精度（% vol）") },
        placeholder = { Text("例如 5% vol 填 5") },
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
    }, style = MaterialTheme.typography.bodyMedium)
}
