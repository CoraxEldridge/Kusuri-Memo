package com.fangshen.manual.ui.settings

import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.list.MochiListSection
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fangshen.manual.FangShenApplication
import com.fangshen.manual.alarm.AlarmScheduler
import com.fangshen.manual.data.BackupTransfer
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoDialog
import kotlinx.coroutines.*

private const val OLD = "com.fangshen.manual"
private const val FALLBACK = "可在旧版导出完整 ZIP，再到新版「设置 → 数据管理 → 导入备份」选择该文件。"
private fun requestIntent() = Intent().setClassName(OLD, "$OLD.MigrationActivity")

private fun unavailable(context: Context): String? {
    val pm = context.packageManager
    if (pm.resolveActivity(requestIntent(), 0) == null) return "未找到支持迁移的旧版，请先安装过渡版 0.1.0。"
    if (pm.checkSignatures(context.packageName, OLD) != PackageManager.SIGNATURE_MATCH)
        return "新旧应用签名不同，无法直接迁移。"
    if (context.checkSelfPermission("$OLD.permission.MIGRATE") != PackageManager.PERMISSION_GRANTED)
        return "未获得旧版迁移权限。"
    return null
}

internal class LegacyMigrationModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FangShenApplication
    private val prefs = app.getSharedPreferences("legacy_import", Context.MODE_PRIVATE)
    var prompt by mutableStateOf(!prefs.getBoolean("seen", false) && unavailable(app) == null)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var success by mutableStateOf(false)
    var needsNotifications by mutableStateOf(false)

    fun dismissPrompt() {
        prompt = false
        prefs.edit().putBoolean("seen", true).apply()
    }

    fun receive(uri: Uri?) {
        if (busy) return
        if (uri == null || uri.scheme != "content" || uri.authority != "$OLD.fileprovider" ||
            uri.pathSegments.take(2) != listOf("shared", "migration") || unavailable(app) != null) {
            message = "无法确认旧版备份来源。$FALLBACK"
            return
        }
        busy = true
        viewModelScope.launch {
            try {
                message = withContext(Dispatchers.IO + NonCancellable) {
                    val transfer = BackupTransfer(app, app.jsonDataStore)
                    val archive = checkNotNull(app.contentResolver.openInputStream(uri)).use { transfer.preview(it) }
                    try {
                        val summary = archive.summary()
                        val (data, merged) = transfer.migrate(archive)
                        val reminders = data.entries.filter { it.type == "SCHEDULE" && it.notify }
                        val refreshed = runCatching { app.contentRepository.applyCustom() }.isSuccess
                        val scheduled = runCatching { AlarmScheduler.rescheduleAll(app, reminders) }.isSuccess
                        withContext(Dispatchers.Main) {
                            success = true
                            needsNotifications = reminders.isNotEmpty() && !AlarmScheduler.notificationsEnabled(app)
                        }
                        buildString {
                            append(if (merged) "已合并，保留新版设置和同名文件。" else "已恢复旧版数据和设置。")
                            append("\n旧版备份包含 $summary。\n旧版数据仍保留，请核对后再卸载。")
                            if (!refreshed) append("\n请重启新版以刷新自定义内容。")
                            if (reminders.isNotEmpty()) {
                                append("\n请确认新版提醒正常后关闭旧版提醒，避免重复通知。")
                                if (!scheduled) append("\n部分提醒未能重新安排，请检查日程。")
                                if (needsNotifications) append("\n请在系统设置中允许新版发送通知。")
                            }
                        }
                    } finally {
                        archive.dispose()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "无法完成迁移，请检查附件和剩余空间。$FALLBACK"
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun LegacyMigration(firstLaunch: Boolean, model: LegacyMigrationModel = viewModel()) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) model.receive(it.data?.data)
        else model.message = "旧版未传回备份，未更改新版数据。可稍后在「数据管理」重试。"
    }
    fun start() {
        model.dismissPrompt()
        model.success = false
        model.needsNotifications = false
        val problem = unavailable(context)
        if (problem != null) model.message = problem + FALLBACK
        else try {
            launcher.launch(requestIntent())
        } catch (e: RuntimeException) {
            model.message = "无法打开旧版。$FALLBACK"
        }
    }
    val detail = "旧版确认后自动导入记录、设置、处方、报告和附件。新版已有数据时自动合并，保留新版设置和同名文件。"
    if (!firstLaunch) {
        MochiListSection(animateHeight = false) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("从旧版迁移", style = MochiTheme.textStyles.titleMedium)
                Text(detail, style = MochiTheme.textStyles.bodyMedium)
                MemoButton(onClick = { start() }, enabled = !model.busy) { Text("一键迁移旧版数据") }
            }
        }
    } else if (model.prompt) {
        MemoDialog(onDismissRequest = model::dismissPrompt,
            title = "从旧版 Kusuri Memo 迁移？",
            text = { Text("$detail\n\n也可以稍后在「设置 → 数据管理」中迁移。") },
            actions = listOf(
                MochiDialogAction("一键迁移", MochiDialogActionRole.Primary, onClick = { start() }),
                MochiDialogAction("稍后", MochiDialogActionRole.Cancel, onClick = model::dismissPrompt),
            ),
        )
    }
    if (model.busy) MemoDialog(onDismissRequest = {},
        text = { Column { Text("正在校验并迁移旧版数据…"); MochiProgressBar(Modifier.fillMaxWidth()) } },
    )
    model.message?.let { result ->
        MemoDialog(onDismissRequest = { model.message = null },
            title = if (model.success) "迁移完成" else "未完成迁移",
            text = { Text(result) },
            actions = listOfNotNull(
                MochiDialogAction("知道了", MochiDialogActionRole.Primary, onClick = { model.message = null }),
                if (model.needsNotifications) MochiDialogAction(
                    "通知设置", MochiDialogActionRole.Cancel,
                    onClick = {
                        context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + context.packageName)))
                    },
                ) else null,
            ),
        )
    }
}
