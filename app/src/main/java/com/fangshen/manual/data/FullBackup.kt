package com.fangshen.manual.data

import com.fangshen.manual.model.parsePrescription
import com.fangshen.manual.model.parseReport
import org.json.JSONObject
import java.io.*
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal val documentFolders = mapOf("reports" to ".rp", "prescriptions" to ".json")
internal val documentLock = Any()
internal const val archiveLimit = 512L * 1024 * 1024
private const val textLimit = 20_000_000L
private const val maxFiles = 10000
private const val signature = "fangshen-full-v1"

internal fun InputStream.copyLimited(out: OutputStream, limit: Long, crc: CRC32? = null): Long {
    val bytes = ByteArray(32 * 1024)
    var total = 0L
    while (true) {
        val n = read(bytes)
        if (n < 0) return total
        total += n
        require(total <= limit) { "备份或单个文件超过大小限制" }
        crc?.update(bytes, 0, n)
        out.write(bytes, 0, n)
    }
}

private fun checkName(name: String) {
    require(name.isNotBlank() && name != "." && name != ".." &&
        name.toByteArray().size <= 255 && name.none { it == '/' || it == '\\' || it == ':' || it.isISOControl() }
    ) { "备份文件名无效" }
}

internal data class BackupFiles(val folder: File, val data: JsonData, val media: Map<Long, File>) {
    private val expected = folder.walkTopDown().filter { it.isFile }.associateWith { it.length() }

    fun requireComplete() {
        require(expected.all { (file, length) -> file.isFile && file.length() == length }) {
            "预览缓存已失效，请重新选择备份文件"
        }
    }

    fun summary(): String = describeImportData(data) + "、" +
        "${folder.countDocs("prescriptions")} 份处方、${folder.countDocs("reports")} 篇报告、${media.size} 个附件"

    fun dispose() { folder.deleteRecursively() }
}

private fun File.countDocs(name: String) = resolve(name).listFiles()?.size ?: 0

internal fun writeFullBackup(
    root: File,
    json: String,
    output: OutputStream,
    attachment: (String) -> Pair<String, InputStream>,
) {
    val data = decodeImportJson(json)
    var remaining = archiveLimit
    var count = 0
    ZipOutputStream(output.buffered()).use { zip ->
        fun add(path: String, source: InputStream, binary: Boolean = false) {
            source.use {
                require(++count <= maxFiles) { "文件数量超过限制" }
                zip.putNextEntry(ZipEntry(path))
                remaining -= it.copyLimited(zip, if (binary) remaining else minOf(textLimit, remaining))
                zip.closeEntry()
            }
        }
        val portable = JSONObject(json)
        val rows = portable.getJSONArray("entries")
        data.entries.forEachIndexed { index, entry ->
            val uri = entry.attachmentUri ?: return@forEachIndexed
            try {
                val (name, input) = attachment(uri)
                input.use {
                    checkName(name)
                    val path = "attachments/${entry.id}/$name"
                    rows.getJSONObject(index).put("attachmentUri", path)
                    add(path, it, binary = true)
                }
            } catch (failure: Exception) {
                throw IOException("无法备份「${entry.title}」的附件，请检查文件权限和大小", failure)
            }
        }
        add("data.json", portable.toString().byteInputStream())
        for ((folder, suffix) in documentFolders) {
            val directory = root.resolve(folder)
            if (!directory.exists()) continue
            val files = directory.listFiles() ?: throw IOException("无法读取 $folder")
            for (file in files.filter { it.isFile && it.name.endsWith(suffix) }) {
                checkName(file.name)
                require(file.length() <= textLimit)
                validateDocument(folder, file)
                add("$folder/${file.name}", file.inputStream())
            }
        }
        val manifest = JSONObject().put("format", signature).put("files", count)
        add("manifest.json", manifest.toString().byteInputStream())
    }
}

private fun validateDocument(folder: String, file: File) {
    val text = file.readText()
    try {
        val root = JSONObject(text)
        if (folder == "reports") {
            require(root.optJSONObject("head") != null)
            parseReport(text)
        } else {
            require(root.optJSONArray("drugs") != null)
            parsePrescription(text)
        }
    } catch (failure: Exception) {
        throw IOException("无法解析 ${file.name}", failure)
    }
}

/** 只解包约定的文件结构，预览期间不写入正式目录。 */
internal fun readFullBackup(archive: File, root: File): BackupFiles {
    require(archive.length() <= archiveLimit + 4_194_304L) { "压缩包过大" }
    val stage = root.resolve(".preview-${UUID.randomUUID()}")
    check(stage.mkdir())
    try {
        val media = mutableMapOf<Long, File>()
        val paths = mutableSetOf<String>()
        var remaining = archiveLimit
        ZipFile(archive).use { zip ->
            require(zip.size() in 2..maxFiles) { "备份文件数量无效" }
            for (item in zip.entries()) {
                val parts = item.name.split('/')
                parts.forEach(::checkName)
                require(!item.isDirectory && paths.add(item.name.lowercase())) { "存在重复文件" }
                val binary = parts.size == 3 && parts[0] == "attachments"
                val file = when {
                    item.name == "data.json" || item.name == "manifest.json" -> stage.resolve(item.name)
                    binary -> {
                        val id = parts[1].toLongOrNull()
                        require(id != null && id > 0 && id.toString() == parts[1] && id !in media)
                        stage.resolve(item.name).also { media[id] = it }
                    }
                    parts.size == 2 && parts[0] in documentFolders &&
                        parts[1].endsWith(documentFolders.getValue(parts[0])) -> stage.resolve(item.name)
                    else -> throw IllegalArgumentException("备份目录结构不受支持")
                }
                val limit = if (binary) remaining else minOf(remaining, textLimit)
                require(item.size in 0..limit) { "备份解压后过大" }
                file.parentFile!!.mkdirs()
                val crc = CRC32()
                val size = zip.getInputStream(item).use { stream ->
                    file.outputStream().use { stream.copyLimited(it, limit, crc) }
                }
                require(size == item.size && crc.value == item.crc) { "文件校验失败" }
                remaining -= size
                if (parts.size == 2) validateDocument(parts[0], file)
            }
            val manifest = JSONObject(stage.resolve("manifest.json").readText())
            require(manifest.getString("format") == signature && manifest.getInt("files") == zip.size() - 1) {
                "备份版本不兼容或内容不完整"
            }
        }
        val data = decodeImportJson(stage.resolve("data.json").readText())
        val refs = data.entries.filter { it.attachmentUri != null }
        require(refs.size == media.size && refs.all { row ->
            val file = media[row.id]
            file != null && row.attachmentUri == "attachments/${row.id}/${file.name}"
        }) { "附件缺失或与台账不一致" }
        return BackupFiles(stage, data, media)
    } catch (error: Throwable) {
        stage.deleteRecursively()
        throw error
    }
}
