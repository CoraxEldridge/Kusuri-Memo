package com.fangshen.manual.ui.drawer

import androidx.compose.foundation.clickable
import com.fangshen.manual.ui.theme.LocalClassic
import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.navigation.MochiSidebarDefaults
import ui.feice.mochi.navigation.MochiSidebarHeader
import ui.feice.mochi.navigation.MochiSidebarItem
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fangshen.manual.ui.navigation.Routes

@Composable
fun AppDrawer(
    onNavigate: (String) -> Unit,
    onClose: () -> Unit,
) {
    val container = MochiSidebarDefaults.colors().background
    val foreground = MochiTheme.colorScheme.onSurface
    val descriptionColor = foreground.copy(alpha = 0.67f).compositeOver(container)
    val dividerColor = foreground.copy(alpha = 0.22f).compositeOver(container)
    val itemColors = MochiSidebarDefaults.colors(
        content = foreground.copy(alpha = 0.90f).compositeOver(container),
    )
    val query = remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Kusuri Memo",
                        style = MochiTheme.textStyles.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "精神活性物质用药手册",
                        style = MochiTheme.textStyles.bodySmall,
                        color = descriptionColor,
                    )
                }
                MemoIconButton(onClick = onClose) {
                    MochiLucideIcon("x", contentDescription = "关闭")
                }
            }
        }
        MochiSidebarHeader(
            query = query.value,
            onQueryChange = { query.value = it },
            placeholder = "搜索菜单",
        )
        MochiHorizontalDivider(color = dividerColor)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val matches = drawerMatches(query.value)
            if (matches.isEmpty()) {
                Text("没有匹配的菜单", Modifier.padding(16.dp), color = descriptionColor)
            }
            matches.forEach { item ->
                if (LocalClassic.current) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onNavigate(item.route) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiLucideIcon(item.icon, tint = foreground)
                        Column {
                            Text(item.label, color = foreground, style = MochiTheme.textStyles.titleSmall)
                            Text(item.description, color = descriptionColor, style = MochiTheme.textStyles.bodySmall)
                        }
                    }
                } else MochiSidebarItem(
                    title = item.label,
                    colors = itemColors,
                    onClick = { onNavigate(item.route) },
                    leading = { MochiLucideIcon(item.icon, contentDescription = item.description) },
                )
            }
        }
    }
}

internal data class Destination(
    val label: String,
    val description: String,
    val icon: String,
    val route: String,
) {
    fun matches(query: String): Boolean =
        label.contains(query.trim(), true) || description.contains(query.trim(), true)
}

private val destinations = listOf(
    Destination("统计", "服药历史、报告与种类统计", "chart-column", Routes.STATS),
    Destination("报告", "按日期编写的服药记录报告", "file-text", Routes.REPORTS),
    Destination("个人画像", "统计精神障碍", "user-round", Routes.PROFILE),
    Destination("预警", "联用药物或特定画像预警", "bell-ring", Routes.ALERTS),
    Destination("药物管理", "查看并管理药物目录", "pill", Routes.DRUG_LIST),
    Destination("手册", "效应词典与机制说明", "book-open", Routes.HANDBOOK),
    Destination("文档", "药理与精神病学通俗读物", "files", Routes.DOCUMENTS),
    Destination("处方", "创建您的药物组合", "receipt-text", Routes.PRESCRIPTIONS),
    Destination("日程", "查看服药与日程提醒", "clock", Routes.SCHEDULE_LIST),
    Destination("设置", "外观、显示与数据管理", "settings", Routes.SETTINGS),
    Destination("关于", "应用信息", "info", Routes.ABOUT),
    Destination("免责声明", "请先阅读", "triangle-exclamation-point", Routes.DISCLAIMER),
)

internal fun drawerMatches(query: String) = destinations.filter { it.matches(query) }
