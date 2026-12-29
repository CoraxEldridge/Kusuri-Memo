package com.fangshen.manual.ui.settings

import com.fangshen.manual.model.VisualMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.model.ButtonFinish
import com.fangshen.manual.model.ChartMode
import com.fangshen.manual.model.ThemeMode
import com.fangshen.manual.ui.LocalApplication
import com.fangshen.manual.ui.LocalRefreshRate
import com.fangshen.manual.ui.RefreshMode
import com.fangshen.manual.ui.components.MemoSwitch
import com.fangshen.manual.ui.navigation.Routes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.theme.MochiGraphics

/**
 * 设置：显示开关（游标线/精麻标识/效应分类）、数据管理入口。
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val app = LocalApplication.current as FangShenApplication
    val jsonData by app.contentRepository.state.collectAsState()
    val settings = jsonData.settings
    val light = settings.visualMode == VisualMode.LIGHTWEIGHT

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    MemoIconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionTitle("显示") }
            item {
                MochiListSection(animateHeight = !mochiReduceMotion()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        MochiSegmentedControl(
                            selectedIndex = settings.themeMode.ordinal,
                            items = ThemeMode.entries.map { it.label }.toImmutableList(),
                            modifier = Modifier.fillMaxWidth(),
                            onSelect = { index -> app.contentRepository.updateSettings { it.copy(themeMode = ThemeMode.entries[index]) } },
                        )
                    }
                }
            }
            item {
                MochiListSection(animateHeight = !mochiReduceMotion()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("全局视觉档位", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        MochiSegmentedControl(
                            selectedIndex = settings.visualMode.ordinal,
                            items = VisualMode.entries.map { it.label }.toImmutableList(),
                            modifier = Modifier.fillMaxWidth(),
                            onSelect = { index -> app.contentRepository.updateSettings { it.copy(visualMode = VisualMode.entries[index]) } },
                        )
                        Text(settings.visualMode.description, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                MochiListSection(animateHeight = !mochiReduceMotion()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("首页按钮材质", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        MochiSegmentedControl(
                            selectedIndex = settings.effectiveFinish(MochiGraphics.shaders).ordinal,
                            items = ButtonFinish.entries.map { it.label }.toImmutableList(),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !light && MochiGraphics.shaders,
                            onSelect = { index -> app.contentRepository.updateSettings { it.copy(buttonFinish = ButtonFinish.entries[index]) } },
                        )
                        Text(
                            when {
                                !MochiGraphics.shaders -> "此设备暂不支持玻璃效果，使用纯色。"
                                light -> "轻量模式暂用纯色，切换档位后恢复${settings.buttonFinish.label}。"
                                else -> settings.buttonFinish.description
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                val refresh = LocalRefreshRate.current
                MochiListSection(animateHeight = !mochiReduceMotion()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("刷新率", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        MochiSegmentedControl(
                            selectedIndex = refresh.mode.ordinal,
                            items = RefreshMode.entries.map { it.label }.toImmutableList(),
                            modifier = Modifier.fillMaxWidth(),
                            onSelect = { index -> refresh.select(RefreshMode.entries[index]) },
                        )
                        Text(when (refresh.mode) {
                            RefreshMode.SMART -> "触摸或滚动时优先高刷，操作结束 2 秒后跟随系统。"
                            RefreshMode.HIGH -> "优先使用当前分辨率下的最高刷新率，可能增加耗电。"
                            RefreshMode.SYSTEM -> "由系统决定刷新率。"
                        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                MochiListSection(animateHeight = !mochiReduceMotion()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("浓度曲线", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        MochiSegmentedControl(
                            selectedIndex = settings.chartMode.ordinal,
                            items = ChartMode.entries.map { when (it) {
                                ChartMode.BY_UNIT -> "分行"
                                ChartMode.UNIFIED -> "统一"
                                ChartMode.RELATIVE -> "相对"
                                ChartMode.HIDDEN -> "隐藏"
                            } }.toImmutableList(),
                            modifier = Modifier.fillMaxWidth(),
                            onSelect = { index -> app.contentRepository.updateSettings { it.copy(chartMode = ChartMode.entries[index]) } },
                        )
                        Text(settings.chartMode.description, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                SwitchRow(
                    title = "成瘾游标线常显",
                    subtitle = "关闭后，仅在高亮某条药物曲线时显示其游标线",
                    checked = settings.showAddictionCursor,
                ) { app.contentRepository.updateSettings { current -> current.copy(showAddictionCursor = it) } }
            }
            item {
                SwitchRow(
                    title = "浓度图像动画",
                    subtitle = if (light) "轻量模式暂时关闭，切换档位后恢复原设置。" else "关闭后切换图像瞬时完成",
                    enabled = !light,
                    checked = !light && settings.chartAnimation,
                ) { app.contentRepository.updateSettings { current -> current.copy(chartAnimation = it) } }
            }

            item { SectionTitle("效应显示") }
            item {
                EffectLevelRow("效应包（综合征）", settings.effectDisplay.packs) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(packs = v)) }
                }
            }
            item {
                EffectLevelRow("急性 · 正面", settings.effectDisplay.acutePositive) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(acutePositive = v)) }
                }
            }
            item {
                EffectLevelRow("急性 · 负面", settings.effectDisplay.acuteNegative) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(acuteNegative = v)) }
                }
            }
            item {
                EffectLevelRow("急性 · 中立", settings.effectDisplay.acuteNeutral) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(acuteNeutral = v)) }
                }
            }
            item {
                EffectLevelRow("慢性 · 正面", settings.effectDisplay.chronicPositive) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(chronicPositive = v)) }
                }
            }
            item {
                EffectLevelRow("慢性 · 负面", settings.effectDisplay.chronicNegative) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(chronicNegative = v)) }
                }
            }
            item {
                EffectLevelRow("慢性 · 中立", settings.effectDisplay.chronicNeutral) { v ->
                    app.contentRepository.updateSettings { current -> current.copy(effectDisplay = current.effectDisplay.copy(chronicNeutral = v)) }
                }
            }

            item { SectionTitle("数据") }
            item {
                MochiListSection(animateHeight = !mochiReduceMotion()) {
                    MochiListRow(
                        title = "数据管理",
                        subtitle = "导入、导出与清除数据",
                        chevron = true,
                        onClick = { onNavigate(Routes.DATA_MANAGEMENT) },
                    )
                }
            }
            item { Spacer(20) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, start = 4.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    MochiListSection(animateHeight = !mochiReduceMotion()) {
        MochiListRow(
            title = title,
            subtitle = subtitle,
            enabled = enabled,
            trailing = { MemoSwitch(label = title, checked = checked, enabled = enabled, onCheckedChange = onChange) },
        )
    }
}

/** 每类效应的显示等级：关 / 轻 / 中 / 重（单选） */
@Composable
private fun EffectLevelRow(title: String, level: Int, onChange: (Int) -> Unit) {
    MochiListSection(animateHeight = !mochiReduceMotion()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            MochiSegmentedControl(
                selectedIndex = level.coerceIn(0, 3),
                onSelect = onChange,
                items = persistentListOf("关", "轻", "中", "重"),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Spacer(height: Int) {
    androidx.compose.foundation.layout.Box(modifier = Modifier.padding(top = height.dp)) {}
}
