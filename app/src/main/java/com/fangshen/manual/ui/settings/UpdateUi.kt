package com.fangshen.manual.ui.settings

import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.list.MochiListSection
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fangshen.manual.BuildConfig
import com.fangshen.manual.data.Update
import com.fangshen.manual.data.downloadUpdate
import com.fangshen.manual.data.latestUpdate
import com.fangshen.manual.ui.components.MemoButton
import com.fangshen.manual.ui.components.MemoDialog
import com.fangshen.manual.ui.components.MemoSwitch
import java.io.File
import kotlinx.coroutines.*
import org.json.JSONObject

internal val LocalUpdates = staticCompositionLocalOf<UpdateModel> { error("缺少更新服务") }

internal class UpdateModel(private val app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    var auto by mutableStateOf(prefs.getBoolean("auto", true))
        private set
    var checking by mutableStateOf(false)
    private fun cached(): Update? = runCatching {
        val json = JSONObject(prefs.getString("available", null) ?: return null)
        Update(json.getString("version"), json.getInt("code"), json.getString("notes"),
            json.getString("url"), json.getLong("size"), json.getString("digest"))
            .takeIf { it.code > BuildConfig.VERSION_CODE }
    }.getOrNull()

    var update by mutableStateOf(cached())
    var status by mutableStateOf(update?.let { "发现新版本 ${it.version}" } ?: "")
    var visible by mutableStateOf(false)
    var progress by mutableStateOf<Int?>(null)
    var errorText by mutableStateOf("")
    var apk by mutableStateOf<File?>(null)
    private var job: Job? = null

    fun toggle(value: Boolean) {
        prefs.edit().putBoolean("auto", value).apply()
        auto = value
        if (value) checkUpdates(false)
    }

    fun checkUpdates(manual: Boolean) {
        if (checking || progress != null) return
        val now = System.currentTimeMillis()
        if (!manual && (!auto || now - prefs.getLong("checked", 0) in 0L until 86400000L)) return
        if (!manual) prefs.edit().putLong("checked", now).apply()
        checking = true
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { latestUpdate() }
                if (!manual && !auto) return@launch
                if (result != update) {
                    apk = null
                    errorText = ""
                }
                update = result
                status = result?.let { "发现新版本 ${it.version}" } ?: "暂无适用更新"
                val cached = result?.let {
                    JSONObject().put("version", it.version).put("code", it.code).put("notes", it.notes)
                        .put("url", it.url).put("size", it.size).put("digest", it.digest).toString()
                }
                prefs.edit().putLong("checked", now).putString("available", cached).apply()
                if (manual && result != null) visible = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "无法检查更新，请稍后重试"
            } finally {
                checking = false
            }
        }
    }

    fun cancel() { job?.cancel() }

    fun download(info: Update) {
        if (progress != null) return
        progress = 0
        errorText = ""
        job = viewModelScope.launch {
            try {
                apk = withContext(Dispatchers.IO) { downloadUpdate(app, info) { progress = it } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorText = "下载或校验失败，请检查网络、存储空间和安装包签名。"
            } finally {
                progress = null
            }
        }
    }
}

@Composable
internal fun UpdateCard() {
    val model = LocalUpdates.current
    MochiListSection(animateHeight = false) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = "自动检查更新"
                Text(label, Modifier.weight(1f), style = MochiTheme.textStyles.titleMedium)
                MemoSwitch(label = label, checked = model.auto, onCheckedChange = model::toggle)
            }
            Text("进入应用时每天最多检查一次 GitHub 正式版。下载前会征求确认，不上传服药数据。",
                style = MochiTheme.textStyles.bodyMedium)
            if (model.status.isNotEmpty()) Text(model.status, style = MochiTheme.textStyles.bodySmall)
            MemoButton(onClick = { model.checkUpdates(true) }, enabled = !model.checking && model.progress == null) {
                Text(if (model.checking) "检查中…" else "检查更新")
            }
        }
    }
}

@Composable
internal fun UpdateDialog(model: UpdateModel) {
    val info = model.update ?: return
    if (!model.visible) return
    val context = LocalContext.current
    fun allowed() = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()
    fun install() {
        val file = model.apk ?: return
        if (!file.isFile) {
            model.apk = null
            model.errorText = "安装包已清理，请重新下载。"
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            model.errorText = ""
        } catch (e: RuntimeException) {
            model.errorText = "无法打开系统安装程序。"
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (allowed()) install() else model.errorText = "请允许此应用安装更新后重试。"
    }
    val percent = model.progress
    MemoDialog(
        onDismissRequest = { if (percent == null) model.visible = false },
        title = "Kusuri Memo ${info.version}",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("安装包 ${info.size / 1048576} MB")
                Text(info.notes.ifBlank { "有新版本可用" })
                if (percent != null) {
                    MochiProgressBar(progress = percent / 100f, modifier = Modifier.fillMaxWidth())
                    Text(if (percent == 100) "正在校验安装包…" else "正在下载 $percent%")
                }
                if (model.apk != null) Text("校验通过。首次安装更新时，请在系统设置中允许此应用安装未知应用。")
                if (model.errorText.isNotEmpty()) Text(model.errorText, color = MochiTheme.colorScheme.error)
            }
        },
        actions = listOfNotNull(
            if (percent == null) MochiDialogAction(
                if (model.apk == null) "下载更新" else "安装更新", MochiDialogActionRole.Primary,
                onClick = {
                    if (model.apk == null) model.download(info)
                    else if (allowed()) install()
                    else try {
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName)))
                    } catch (e: RuntimeException) {
                        model.errorText = "请在系统设置中开启安装未知应用权限。"
                    }
                },
            ) else null,
            MochiDialogAction(if (percent == null) "稍后" else "取消下载", MochiDialogActionRole.Cancel, onClick = { if (percent == null) model.visible = false else model.cancel() }),
        ),
    )
}
