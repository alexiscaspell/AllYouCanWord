package com.worder.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST_RELEASE_URL =
    "https://api.github.com/repos/alexiscaspell/AllYouCanWord/releases/latest"

data class ReleaseInfo(
    val version: String,
    val apkUrl: String,
)

enum class InstallLaunchResult {
    STARTED,
    NEEDS_PERMISSION,
}

fun normalizeVersion(raw: String): String =
    raw.trim().removePrefix("v").removePrefix("V")

fun isNewerVersion(latest: String, current: String): Boolean {
    val latestParts = normalizeVersion(latest).split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val currentParts = normalizeVersion(current).split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val size = maxOf(latestParts.size, currentParts.size)
    for (i in 0 until size) {
        val l = latestParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (l != c) return l > c
    }
    return false
}

object AppUpdater {
    suspend fun checkLatestRelease(television: Boolean): ReleaseInfo = withContext(Dispatchers.IO) {
        val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AllYouCanWord-Android")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("GitHub API returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val version = normalizeVersion(json.getString("tag_name"))
            val assets = json.optJSONArray("assets")
            val flavor = if (television) "tv" else "phone"
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "").lowercase()
                    if (name.endsWith(".apk") && name.contains(flavor)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }
            }
            ReleaseInfo(
                version = version,
                apkUrl = apkUrl ?: error("No $flavor APK found in release v$version"),
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(context: Context, apkUrl: String, version: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "allyoucanword-$version.apk")
        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "AllYouCanWord-Android")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("Download failed with HTTP $code")
            }
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            target
        } finally {
            conn.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File): InstallLaunchResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return InstallLaunchResult.NEEDS_PERMISSION
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return InstallLaunchResult.STARTED
    }
}
