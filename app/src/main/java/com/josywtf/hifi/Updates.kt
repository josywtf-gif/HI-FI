package com.josywtf.hifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Release(val version: String, val downloadUrl: String, val size: Long)

fun isNewerVersion(candidate: String, installed: String): Boolean {
    fun parts(value: String): List<Int>? {
        val normalized = value.removePrefix("v")
        if (!Regex("[0-9]+[.][0-9]+[.][0-9]+").matches(normalized)) return null
        val numbers = normalized.split(".").map { it.toIntOrNull() ?: return null }
        return numbers
    }
    val a = parts(candidate) ?: return false
    val b = parts(installed) ?: return false
    for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
    return false
}

suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
    val connection = URL("https://api.github.com/repos/josywtf-gif/HI-FI/releases/latest")
        .openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "HI-FI-Android")
        val code = connection.responseCode
        if (code == 404) return@withContext null
        check(code == 200) { "HTTP " + code }
        val obj = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val tag = obj.getString("tag_name")
        check(Regex("v?[0-9]+[.][0-9]+[.][0-9]+").matches(tag))
        val version = tag.removePrefix("v")
        val assets = obj.getJSONArray("assets")
        val expected = "HI-FI-v" + version + ".apk"
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name") != expected) continue
            val url = asset.getString("browser_download_url")
            val size = asset.getLong("size")
            check(url == "https://github.com/josywtf-gif/HI-FI/releases/download/" + tag + "/" + expected)
            check(size in 1L..200L * 1024 * 1024)
            return@withContext Release(tag, url, size)
        }
        error("APK отсутствует в релизе")
    } finally { connection.disconnect() }
}

private fun updateDirectory(context: Context) = File(context.filesDir, "updates")

/** Only files created by the updater are eligible for deletion. */
fun cleanupInstalledUpdates(context: Context) {
    updateDirectory(context).listFiles()?.forEach { file ->
        val version = Regex("HI-FI-v([0-9]+[.][0-9]+[.][0-9]+)[.]apk")
            .matchEntire(file.name)?.groupValues?.get(1)
        if (version != null && !isNewerVersion(version, BuildConfig.VERSION_NAME)) file.delete()
        else if (file.name.startsWith("update-") && file.name.endsWith(".part.apk") &&
            System.currentTimeMillis() - file.lastModified() > 24L * 60 * 60 * 1000) file.delete()
    }
}

class UpdateFileProvider : FileProvider()

class UpdateInstalledReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) cleanupInstalledUpdates(context)
    }
}

@Suppress("DEPRECATION")
private fun verifyApk(context: Context, file: File, release: Release) {
    val pm = context.packageManager
    val archive = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNATURES)
        ?: error("Некорректный APK")
    val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
    check(archive.packageName == context.packageName)
    check(archive.versionName == release.version.removePrefix("v"))
    check(PackageInfoCompat.getLongVersionCode(archive) > PackageInfoCompat.getLongVersionCode(installed))
    val expected = installed.signatures.orEmpty().toSet()
    check(expected.isNotEmpty() && archive.signatures.orEmpty().toSet() == expected)
}

suspend fun downloadRelease(context: Context, release: Release, onProgress: (Int) -> Unit): File =
    withContext(Dispatchers.IO) {
        check(isNewerVersion(release.version, BuildConfig.VERSION_NAME))
        val directory = updateDirectory(context)
        check(directory.isDirectory || directory.mkdirs())
        val target = File(directory, "HI-FI-v" + release.version.removePrefix("v") + ".apk")
        if (target.isFile && target.length() == release.size &&
            runCatching { verifyApk(context, target, release) }.isSuccess) {
            withContext(Dispatchers.Main) { onProgress(100) }
            return@withContext target
        }
        val partial = File.createTempFile("update-", ".part.apk", directory)
        val connection = URL(release.downloadUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "HI-FI-Android")
            check(connection.responseCode == 200)
            check(connection.url.protocol == "https")
            var count = 0L
            var last = -1
            connection.inputStream.use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        count += read
                        check(count <= release.size)
                        output.write(buffer, 0, read)
                        val percent = (count * 100 / release.size).toInt()
                        if (percent != last) {
                            last = percent
                            withContext(Dispatchers.Main) { onProgress(percent) }
                        }
                    }
                }
            }
            check(count == release.size)
            ensureActive()
            verifyApk(context, partial, release)
            check(!target.exists() || target.delete())
            check(partial.renameTo(target))
            target
        } finally {
            connection.disconnect()
            partial.delete()
        }
    }
