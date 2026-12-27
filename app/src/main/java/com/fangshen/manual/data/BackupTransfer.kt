package com.fangshen.manual.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

internal class BackupTransfer(private val context: Context, private val store: JsonDataStore) {
    private val resolver get() = context.contentResolver

    fun export(destination: Uri): Long {
        val temp = createArchive(context.cacheDir)
        try {
            val output = resolver.openOutputStream(destination, "wt") ?: throw IOException("无法写入目标文件")
            return output.use { out -> temp.inputStream().use { it.copyTo(out) } }
        } finally {
            temp.delete()
        }
    }

    fun createArchive(folder: File): File {
        folder.mkdirs()
        val temp = File.createTempFile("complete-", ".zip", folder)
        try {
            synchronized(store) {
                synchronized(documentLock) {
                    temp.outputStream().use { writeFullBackup(store.dir, store.exportJsonString(), it, ::openAttachment) }
                }
            }
            require(temp.length() <= archiveLimit + 4_194_304L) { "完整备份过大" }
            return temp
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    private fun openAttachment(raw: String): Pair<String, InputStream> {
        val uri = Uri.parse(raw)
        if (uri.scheme == "file") {
            val voice = File(requireNotNull(uri.path)).canonicalFile
            require(voice.parentFile == context.filesDir.resolve("voice").canonicalFile)
            return voice.name to voice.inputStream()
        }
        require(uri.scheme == "content")
        if (uri.authority == context.packageName + ".fileprovider") {
            require(uri.pathSegments.firstOrNull() == "restored_media")
        }
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "attachment"
        val input = openContent(uri)
        return name.replace('/', '_').replace('\\', '_').replace(':', '_') to input
    }

    private fun openContent(uri: Uri): InputStream =
        resolver.openInputStream(uri) ?: throw IOException("附件不可读")

    fun preview(stream: InputStream): BackupFiles {
        val temp = File.createTempFile("import-", ".zip", context.cacheDir)
        return try {
            temp.outputStream().use { stream.copyLimited(it, archiveLimit + 4_194_304L) }
            readFullBackup(temp, context.cacheDir)
        } finally {
            temp.delete()
        }
    }

    /** 仅使用预览中已校验的文件。原设备的 URI 不会用于读取或打开附件。 */
    fun restore(bundle: BackupFiles, merge: Boolean): JsonData =
        restoreWith(bundle) { rows -> store.importData(rows, bundle.folder, merge) }

    /** 在同一个临界区决定是否合并并提交，避免迁移期间新增的数据被覆盖。 */
    fun migrate(bundle: BackupFiles): Pair<JsonData, Boolean> = restoreWith(bundle) { incoming ->
        synchronized(store) {
            synchronized(documentLock) {
                val merge = store.snapshot() != JsonData() || documentFolders.any { (name, suffix) ->
                    val directory = store.dir.resolve(name)
                    directory.exists() && checkNotNull(directory.listFiles()).any { it.name.endsWith(suffix) }
                }
                store.importData(incoming, bundle.folder, merge) to merge
            }
        }
    }

    private fun <T> restoreWith(bundle: BackupFiles, commit: (JsonData) -> T): T {
        bundle.requireComplete()
        val added = mutableListOf<File>()
        try {
            val rows = bundle.data.entries.map { row ->
                val source = bundle.media[row.id] ?: return@map row
                val digest = MessageDigest.getInstance("SHA-256")
                source.inputStream().use { input ->
                    val buffer = ByteArray(32768)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        digest.update(buffer, 0, n)
                    }
                }
                val key = digest.digest().joinToString("") { "%02x".format(it) }
                val dest = context.filesDir.resolve("restored_media").resolve(key).resolve(source.name)
                if (!dest.exists()) {
                    added.add(dest)
                    source.copyTo(dest)
                }
                val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", dest)
                row.copy(attachmentUri = uri.toString())
            }
            return commit(bundle.data.copy(entries = rows))
        } catch (e: Exception) {
            added.forEach { it.delete() }
            throw e
        }
    }
}
