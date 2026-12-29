package com.fangshen.manual.ui.common

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.fangshen.manual.model.DrugInfo
import ui.feice.mochi.basic.MochiSearchToolbar

internal fun List<DrugInfo>.matchingDrugs(query: String): List<DrugInfo> {
    val key = query.trim()
    return filter { drug ->
        !drug.hiddenFromCatalog && (key.isEmpty() ||
            drug.name.contains(key, ignoreCase = true) ||
            drug.managementClass.label.contains(key, ignoreCase = true) ||
            drug.moleculeTag.contains(key, ignoreCase = true) ||
            drug.subjectiveTags.any { it.contains(key, ignoreCase = true) } ||
            drug.effectTags.any { it.contains(key, ignoreCase = true) })
    }
}

@Composable
internal fun DrugSearch(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    MochiSearchToolbar(
        query = query,
        onQueryChange = onChange,
        modifier = modifier,
        placeholder = "搜索药名、类别或标签",
        windowInsets = WindowInsets(0, 0, 0, 0),
        edgeColor = Color.Transparent,
        onCancel = { onChange(""); focus.clearFocus() },
        onSearch = { focus.clearFocus() },
    )
}
