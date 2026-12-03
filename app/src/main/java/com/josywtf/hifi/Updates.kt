package com.josywtf.hifi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Release(val version: String, val page: String)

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
        Release(tag, "https://github.com/josywtf-gif/HI-FI/releases/tag/" + tag)
    } finally { connection.disconnect() }
}
