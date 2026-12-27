package com.pulseeq.studio.data

import com.pulseeq.studio.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String
)

object UpdateChecker {
    private const val REPO_API_LATEST =
        "https://api.github.com/repos/prabir-hansda/ZxPEQ/releases/latest"

    suspend fun checkForUpdate(): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(REPO_API_LATEST).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ZxPEQ-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                return@runCatching null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            if (tag.isEmpty()) return@runCatching null
            val htmlUrl = json.optString("html_url", "https://github.com/prabir-hansda/ZxPEQ/releases/latest")
            val notes = json.optString("body", "New improvements and bug fixes available.").trim()
                .ifEmpty { "New improvements and bug fixes available." }

            // Prefer direct .apk release asset link
            var apkUrl = htmlUrl
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", htmlUrl)
                        break
                    }
                }
            }

            val currentClean = cleanVersion(BuildConfig.VERSION_NAME)
            val latestClean = cleanVersion(tag)
            if (isNewerVersion(latestClean, currentClean)) {
                AppUpdateInfo(
                    latestVersion = "v$latestClean",
                    currentVersion = "v$currentClean",
                    releaseNotes = notes,
                    downloadUrl = apkUrl,
                    releasePageUrl = htmlUrl
                )
            } else {
                null
            }
        }
    }

    private fun cleanVersion(v: String): String =
        v.trim().removePrefix("v").removePrefix("V").substringBefore("-").trim()

    fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }
}
