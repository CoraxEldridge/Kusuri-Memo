package com.fangshen.manual.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.fangshen.manual.BuildConfig
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import org.json.JSONArray
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal data class Update(val version: String, val code: Int, val notes: String,
    val url: String, val size: Long, val digest: String)

private const val repo = "CoraxEldridge/Kusuri-Memo"
private const val api = "https://api.github.com/repos/$repo/releases?per_page=30"
private val assetName = Regex("""Kusuri-Memo-com\.kusuri\.memo-([0-9]+)-([0-9]+\.[0-9]+\.[0-9]+)-${BuildConfig.BUILD_TYPE}\.apk""")

private suspend fun <T> request(address: String, read: suspend (HttpsURLConnection) -> T): T {
    var url = URL(address)
    repeat(6) {
        require(url.protocol == "https" && url.host in setOf("api.github.com", "github.com",
            "release-assets.githubusercontent.com", "objects.githubusercontent.com"))
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 20000
            connection.setRequestProperty("User-Agent", "Kusuri-Memo")
            when (connection.responseCode) {
                200 -> return read(connection)
                301, 302, 303, 307, 308 -> url = URL(url, checkNotNull(connection.getHeaderField("Location")))
                else -> error("HTTP ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }
    error("重定向过多")
}

internal suspend fun latestUpdate(): Update? = request(api) { response ->
    val releases = JSONArray(response.inputStream.bufferedReader().use { it.readText() })
    var best: Update? = null
    for (i in 0 until releases.length()) {
        val release = releases.getJSONObject(i)
        if (release.getBoolean("draft") || release.getBoolean("prerelease")) continue
        val assets = release.getJSONArray("assets")
        for (j in 0 until assets.length()) {
            val asset = assets.getJSONObject(j)
            val name = asset.getString("name")
            val (number, version) = assetName.matchEntire(name)?.destructured ?: continue
            val code = number.toIntOrNull() ?: continue
            if (code <= (best?.code ?: BuildConfig.VERSION_CODE)) continue
            val url = asset.getString("browser_download_url")
            if (!url.startsWith("https://github.com/$repo/releases/download/") || !url.endsWith("/$name")) continue
            val size = asset.getLong("size")
            val digest = asset.optString("digest")
            require(size in 1..268435456L && digest.matches(Regex("sha256:[a-f0-9]{64}")))
            best = Update(version, code, release.optString("body").take(2500), url, size, digest.substringAfter(':'))
        }
    }
    best
}

@Suppress("DEPRECATION")
private fun verifyPackage(context: Context, file: File, update: Update) {
    val pm = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    fun signers(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28)
        checkNotNull(info.signingInfo).apkContentsSigners.toSet() else checkNotNull(info.signatures).toSet()
    val apk = checkNotNull(pm.getPackageArchiveInfo(file.path, flags))
    val installed = pm.getPackageInfo(context.packageName, flags)
    require(apk.packageName == installed.packageName && apk.versionName == update.version &&
        PackageInfoCompat.getLongVersionCode(apk) == update.code.toLong() &&
        update.code > PackageInfoCompat.getLongVersionCode(installed))
    val current = signers(installed)
    require(current.isNotEmpty() && signers(apk) == current)
}

internal suspend fun downloadUpdate(context: Context, update: Update, progress: (Int) -> Unit): File {
    val dir = context.cacheDir.resolve("shared/updates").apply { mkdirs() }
    val file = File.createTempFile("update-", ".apk", dir)
    try {
        val hash = MessageDigest.getInstance("SHA-256")
        var total = 0L
        request(update.url) { connection ->
            connection.inputStream.use { input ->
                file.outputStream().buffered().use { out ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= update.size)
                        hash.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                        progress((100 * total / update.size).toInt())
                    }
                }
            }
        }
        require(total == update.size && hash.digest().joinToString("") { "%02x".format(it) } == update.digest)
        verifyPackage(context, file, update)
        dir.listFiles()?.filter { it != file && it.name.startsWith("update-") }?.forEach { it.delete() }
        return file
    } catch (failure: Exception) {
        file.delete()
        throw failure
    }
}
