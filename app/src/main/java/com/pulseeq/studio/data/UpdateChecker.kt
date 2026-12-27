package com.pulseeq.studio.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.pulseeq.studio.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val apkFileName: String = "ZxPEQ-update.apk",
    val fileSizeBytes: Long = 0L
)

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateDownloadState()
    data class ReadyToInstall(val file: File, val awaitingPermission: Boolean = false) : UpdateDownloadState()
    data class Error(val message: String) : UpdateDownloadState()
}

enum class InstallLaunchResult {
    STARTED,
    NEEDS_PERMISSION,
    FAILED
}

object UpdateChecker {
    private const val REPO_API_LATEST =
        "https://api.github.com/repos/prabir-hansda/ZxPEQ/releases/latest"
    private const val MAX_REDIRECTS = 6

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
            var apkName = "ZxPEQ-${cleanVersion(tag)}.apk"
            var apkSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", htmlUrl)
                        apkName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        apkSize = asset.optLong("size", 0L)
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
                    releasePageUrl = htmlUrl,
                    apkFileName = apkName,
                    fileSizeBytes = apkSize
                )
            } else {
                null
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply {
                if (exists()) {
                    listFiles()?.forEach { it.delete() }
                } else {
                    mkdirs()
                }
            }
            val safeName = info.apkFileName.ifBlank { "ZxPEQ-update.apk" }
            val tempFile = File(updatesDir, "$safeName.part")
            val finalFile = File(updatesDir, safeName)

            val conn = openWithRedirects(info.downloadUrl)
            try {
                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    error("Download failed (HTTP $code)")
                }
                val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: info.fileSizeBytes
                var downloaded = 0L
                var lastReportMs = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 100L || (contentLength > 0L && downloaded >= contentLength)) {
                                lastReportMs = now
                                onProgress(downloaded, contentLength)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded < 500_000L) {
                    tempFile.delete()
                    error("Downloaded file looks incomplete (${downloaded / 1024} KB)")
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(downloaded, if (contentLength > 0L) contentLength else downloaded)
                finalFile
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openWithRedirects(urlStr: String): HttpURLConnection {
        var currentUrl = urlStr
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/octet-stream, */*")
                setRequestProperty("User-Agent", "ZxPEQ-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("Redirect missing location header")
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects while downloading APK")
    }

    fun launchInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        if (!context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            return InstallLaunchResult.NEEDS_PERMISSION
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.STARTED
        }.getOrDefault(InstallLaunchResult.FAILED)
    }

    fun formatBytes(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes >= 1_048_576L -> String.format("%.1f MB", bytes / 1_048_576.0)
        else -> "${bytes / 1024} KB"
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
