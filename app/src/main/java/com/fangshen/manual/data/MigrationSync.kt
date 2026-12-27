package com.fangshen.manual.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract as Docs
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*

internal val documentChanges = Channel<Unit>(Channel.CONFLATED)

internal class MigrationSync(context: Context, store: JsonDataStore, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("migration", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private val transfer = BackupTransfer(context, store)
    private val lock = Mutex()
    private val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val requests = Channel<Unit>(Channel.CONFLATED)
    private fun tree() = prefs.getString("tree", null)?.let(Uri::parse)
    val enabled = MutableStateFlow(tree() != null)
    val status = MutableStateFlow(summary())

    private fun summary(): String {
        val folder = tree() ?: return "尚未开启"
        val last = prefs.getString("last", null) ?: "等待首次同步"
        return Docs.getTreeDocumentId(folder) + "\n" + last
    }

    init {
        scope.launch {
            context.cacheDir.resolve("shared/migration").listFiles()?.forEach {
                if (System.currentTimeMillis() - it.lastModified() > 86400000L) it.delete()
            }
        }
        scope.launch { store.state.collect { request() } }
        scope.launch { for (event in documentChanges) request() }
        scope.launch {
            for (event in requests) {
                delay(1800)
                requests.tryReceive()
                lock.withLock {
                    val folder = tree() ?: return@withLock
                    status.value = "正在同步完整备份…"
                    try {
                        save(folder)
                        status.value = summary()
                    } catch (e: Exception) {
                        status.value = "同步失败，请检查目录权限、空间和附件，或重新选择目录。\n" + summary()
                    }
                }
            }
        }
    }

    fun request() {
        if (enabled.value) requests.trySend(Unit)
    }

    fun configure(folder: Uri?) {
        scope.launch {
            lock.withLock {
                val old = tree()
                try {
                    if (folder != null) resolver.takePersistableUriPermission(folder, flags)
                    if (old != folder) {
                        check(prefs.edit().clear().putString("tree", folder?.toString()).commit())
                        if (old != null) runCatching { resolver.releasePersistableUriPermission(old, flags) }
                    }
                    enabled.value = folder != null
                    status.value = summary()
                    request()
                } catch (e: Exception) {
                    status.value = "无法保存目录授权，请选择本机可写文件夹。\n" + summary()
                }
            }
        }
    }

    private fun save(folder: Uri) {
        val parent = Docs.buildDocumentUriUsingTree(folder, Docs.getTreeDocumentId(folder))
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(Date())
        val name = "Kusuri-Memo-$stamp.zip"
        val previous = prefs.getString("current", null)
        val expired = prefs.getString("previous", null)
        var output = checkNotNull(Docs.createDocument(resolver, parent,
            "application/octet-stream", "$name.partial"))
        try {
            val bytes = transfer.export(output)
            resolver.openAssetFileDescriptor(output, "r")?.use { file ->
                check(file.length < 0 || file.length == bytes)
            }
            output = checkNotNull(Docs.renameDocument(resolver, output, name))
            check(prefs.edit().putString("previous", previous).putString("current", output.toString())
                .putString("last", "最近同步 · $name").commit())
        } catch (e: Exception) {
            runCatching { Docs.deleteDocument(resolver, output) }
            throw e
        }
        if (expired != null && expired != previous && expired != output.toString()) {
            runCatching { Docs.deleteDocument(resolver, Uri.parse(expired)) }
        }
    }
}
