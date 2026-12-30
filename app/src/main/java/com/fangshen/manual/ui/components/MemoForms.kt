package com.fangshen.manual.ui.components

import com.fangshen.manual.ui.theme.Text
import com.fangshen.manual.ui.theme.ProvideTextStyle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import java.util.Locale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.*
import ui.feice.mochi.picker.*
import java.util.Calendar

@Composable
internal fun MemoField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    readOnly: Boolean = false,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
) {
    val scheme = MochiTheme.colorScheme
    if (com.fangshen.manual.ui.theme.LocalClassic.current && !readOnly) {
        ui.feice.mochi.m3.M3OutlinedTextField(
            value, onValueChange, modifier, singleLine = singleLine,
            minLines = minLines, maxLines = maxLines, keyboardOptions = keyboardOptions,
            label = { Text(label) }, placeholder = { Text(placeholder) },
            trailingIcon = trailingIcon, supportingText = supportingText, isError = isError,
        )
        return
    }
    val hint = if (isError) scheme.error else scheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = hint, style = MochiTheme.textStyles.labelMedium)
        if (readOnly) {
            MochiSurface(color = scheme.surfaceContainerHigh, shape = MochiTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(value.ifBlank { placeholder }, Modifier.weight(1f))
                    trailingIcon?.invoke()
                }
            }
        } else {
            val colors = MochiTextFieldDefaults.colors()
            val shape = if (minLines > 1) MochiTheme.shapes.medium else MochiTextFieldDefaults.Shape
            MochiTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth()
                    .background(if (isError) colors.errorContainer else colors.container, shape)
                    .heightIn(min = (minLines * 22 + 20).dp)
                    .semantics { contentDescription = label },
                placeholder = placeholder,
                singleLine = singleLine,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                trailing = trailingIcon,
                colors = MochiTextFieldDefaults.colors(container = Color.Transparent),
                shape = shape,
                clearButton = false,
            )
        }
        if (supportingText != null) {
            CompositionLocalProvider(LocalContentColor provides hint) {
                ProvideTextStyle(MochiTheme.textStyles.bodySmall, supportingText)
            }
        }
    }
}

@Composable
internal fun MemoPage(
    topBar: @Composable () -> Unit,
    containerColor: Color = MochiTheme.colorScheme.background,
    floatingActionButton: (@Composable () -> Unit)? = null,
    toastHost: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    MochiSurface(Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape,
        color = containerColor, contentColor = MochiTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize()) {
            topBar()
            Box(Modifier.weight(1f).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
                content(PaddingValues(0.dp))
                if (floatingActionButton != null) {
                    Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { floatingActionButton() }
                }
            }
        }
        toastHost?.invoke()
    }
}

@Composable
internal fun MemoDateDialog(
    initial: Long,
    dismiss: () -> Unit,
    confirm: String = "确定",
    onSelected: (Long) -> Unit,
) {
    val calendar = remember(initial) { Calendar.getInstance().apply { timeInMillis = initial } }
    var date by remember(initial) {
        mutableStateOf(MochiDate(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH)))
    }
    MemoDialog(dismiss, "选择日期", text = {
        // 中文表单统一按年、月、日排列，避免英文长月份在窄弹窗中截断。
        val config = LocalConfiguration.current
        val chinese = remember(config) { Configuration(config).apply { setLocale(Locale.SIMPLIFIED_CHINESE) } }
        CompositionLocalProvider(LocalConfiguration provides chinese) {
            MochiDatePicker(date, { date = it }, Modifier.fillMaxWidth())
        }
    }, actions = listOf(
        MochiDialogAction(confirm, onClick = {
            onSelected(selectedDateMillis(calendar, date))
        }),
        MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = dismiss),
    ))
}

@Composable
internal fun MemoTimeDialog(initial: Long, dismiss: () -> Unit, onSelected: (Long) -> Unit) {
    val calendar = remember(initial) { Calendar.getInstance().apply { timeInMillis = initial } }
    var time by remember(initial) {
        mutableStateOf(MochiTime(calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE)))
    }
    MemoDialog(dismiss, "选择时间", text = {
        MochiTimePicker(time, { time = it }, Modifier.fillMaxWidth(), is24Hour = true)
    }, actions = listOf(
        MochiDialogAction("确定", onClick = {
            onSelected(selectedTimeMillis(calendar, time))
        }),
        MochiDialogAction("取消", MochiDialogActionRole.Cancel, onClick = dismiss),
    ))
}

internal fun selectedDateMillis(source: Calendar, date: MochiDate): Long =
    (source.clone() as Calendar).apply {
        set(date.year, date.month - 1, date.day)
    }.timeInMillis

internal fun selectedTimeMillis(source: Calendar, time: MochiTime): Long =
    (source.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, time.hour)
        set(Calendar.MINUTE, time.minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
