package com.fangshen.manual.ui.common

import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.fangshen.manual.ui.components.MemoIconButton
import com.fangshen.manual.core.isEthanol

import com.fangshen.manual.ui.theme.drugMarkerColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import ui.feice.mochi.list.LocalMochiSegmentedLists
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.formatDoseBD
import com.fangshen.manual.model.DrugInfo

@Composable
fun DrugPickCard(
    drug: DrugInfo,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    favorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
) {
    val hasTablet = drug.tabletDose?.let { it > java.math.BigDecimal.ZERO } == true
    // 分类按药物标签中的第一个标签（如“抗精神病剂”“心境稳定剂”“抗抑郁剂”）
    val classify = drug.subjectiveTags.firstOrNull() ?: drug.managementClass.label
    MochiListRow(
        title = drug.name,
        subtitle = classify + if (hasTablet || drug.isEthanol) "" else " · 长按输入剂量",
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .pressableCard(onClick, onLongClick),
        // 分段列表会给 Symbol 自动加圆底，分类色条直接使用自绘内容。
        leadingStyle = if (LocalMochiSegmentedLists.current) MochiListLeadingStyle.Tile else MochiListLeadingStyle.Symbol,
        leading = {
            Box(
                Modifier.width(6.dp).height(36.dp).clip(RoundedCornerShape(3.dp))
                    .background(drugMarkerColor(Color(com.fangshen.manual.model.SubjectiveTagColors.colorOf(drug)))),
            )
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = when {
                            drug.isEthanol -> "mL · % vol"
                            hasTablet -> formatDoseBD(drug.tabletDose!!) + " " + drug.doseUnit.shortLabel
                            else -> "—"
                        },
                        style = MochiTheme.textStyles.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = drug.route.label,
                        style = MochiTheme.textStyles.bodySmall,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onFavorite != null) {
                    MemoIconButton(onClick = { onFavorite() }, modifier = Modifier.semantics { selected = favorite }) {
                        MochiLucideIcon(
                            "star",
                            style = if (favorite) MochiIconStyle.Filled else MochiIconStyle.Outline,
                            contentDescription = if (favorite) "取消收藏${drug.name}" else "收藏${drug.name}",
                        )
                    }
                }
            }
        },
    )
}
