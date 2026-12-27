package com.fangshen.manual

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.fangshen.manual.data.BackupTransfer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** 由新版通过显式 Activity Result 请求。只返回用户确认的单个只读 ZIP。 */
class MigrationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val caller = callingPackage
        if (caller == null || caller == packageName ||
            packageManager.checkSignatures(packageName, caller) != PackageManager.SIGNATURE_MATCH) {
            finish()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("迁移到新版 Kusuri Memo？")
            .setMessage("将服药记录、画像、设置、处方、报告和关联附件等完整备份发送给同签名应用 $caller。旧版数据会保留。")
            .setNegativeButton("取消") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .setPositiveButton("允许迁移") { _, _ -> transfer() }
            .show()
    }

    private fun transfer() = lifecycleScope.launch {
        val progress = AlertDialog.Builder(this@MigrationActivity)
            .setMessage("正在准备完整备份…")
            .setOnCancelListener { finish() }.show()
        val app = application as FangShenApplication
        try {
            check(app.startup.first { it != FangShenApplication.Startup.LOADING } ==
                FangShenApplication.Startup.READY)
            val archive = withContext(Dispatchers.IO) {
                BackupTransfer(app, app.jsonDataStore).createArchive(cacheDir.resolve("shared/migration"))
            }
            if (isFinishing) {
                archive.delete()
                return@launch
            }
            val uri = FileProvider.getUriForFile(app, "$packageName.fileprovider", archive)
            setResult(RESULT_OK, Intent().setDataAndType(uri, "application/zip")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            finish()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            AlertDialog.Builder(this@MigrationActivity)
                .setMessage("无法准备迁移，请检查旧版数据、附件权限和剩余空间。")
                .setOnDismissListener { finish() }.setPositiveButton("关闭", null).show()
        } finally {
            if (!isDestroyed) progress.dismiss()
        }
    }
}
