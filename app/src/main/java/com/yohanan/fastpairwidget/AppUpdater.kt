package com.yohanan.fastpairwidget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class AppUpdate(
    val versionCode: Long,
    val versionName: String,
    val notes: String,
    val apkUrl: String
)

object AppUpdater {
    // החלף כאן לשם המאגר החדש שלך ב-GitHub, למשל: "yoymnr2009-commits/fastpair-widget-pro"
    private const val GITHUB_REPO = "yoymnr2009-commits/fastpair-widget-pro"
    private const val TAG_PREFIX = "pro-v"
    private const val APK_ASSET = "FastPairWidget-Pro.apk"
    private val executor = Executors.newSingleThreadExecutor()

    fun isConfigured(): Boolean = !GITHUB_REPO.contains("YOUR_GITHUB_USERNAME")

    fun check(context: Context, callback: (Result<AppUpdate?>) -> Unit) {
        if (!isConfigured()) {
            callback(Result.failure(IllegalStateException("יש להגדיר קודם את GITHUB_REPO בקובץ AppUpdater.kt (ראה SIGNING_GUIDE_HE.md).")))
            return
        }
        val appContext = context.applicationContext
        val url = "https://api.github.com/repos/$GITHUB_REPO/releases?per_page=30"
        executor.execute {
            val result = runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "FastPairWidget-Pro")
                }
                try {
                    if (connection.responseCode !in 200..299) {
                        error("שרת העדכונים החזיר שגיאה ${connection.responseCode}")
                    }
                    val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
                    val currentCode = if (Build.VERSION.SDK_INT >= 28) {
                        appContext.packageManager.getPackageInfo(appContext.packageName, 0).longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionCode.toLong()
                    }
                    var newest: AppUpdate? = null
                    for (i in 0 until releases.length()) {
                        val release = releases.getJSONObject(i)
                        if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
                        val tag = release.optString("tag_name")
                        if (!tag.startsWith(TAG_PREFIX)) continue
                        val versionName = tag.removePrefix(TAG_PREFIX)
                        val body = release.optString("body")
                        val versionCode = Regex("(?m)^versionCode:\\s*(\\d+)\\s*$")
                            .find(body)?.groupValues?.get(1)?.toLongOrNull() ?: continue
                        val assets = release.optJSONArray("assets") ?: continue
                        var apkUrl: String? = null
                        for (j in 0 until assets.length()) {
                            val asset = assets.getJSONObject(j)
                            if (asset.optString("name") == APK_ASSET) {
                                apkUrl = asset.optString("browser_download_url")
                                break
                            }
                        }
                        if (apkUrl.isNullOrBlank() || versionCode <= currentCode) continue
                        if (newest == null || versionCode > newest.versionCode) {
                            newest = AppUpdate(versionCode, versionName, body, apkUrl)
                        }
                    }
                    newest
                } finally {
                    connection.disconnect()
                }
            }
            Handler(context.mainLooper).post { callback(result) }
        }
    }

    fun downloadAndInstall(context: Context, update: AppUpdate, callback: (Result<String>) -> Unit) {
        val appContext = context.applicationContext
        executor.execute {
            val result = runCatching {
                val folder = File(appContext.cacheDir, "updates").apply { mkdirs() }
                val apk = File(folder, "fastpair-pro-${update.versionName}.apk")
                val connection = (URL(update.apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "FastPairWidget-Pro")
                }
                try {
                    if (connection.responseCode !in 200..299) {
                        error("הורדת העדכון נכשלה: HTTP ${connection.responseCode}")
                    }
                    connection.inputStream.use { input ->
                        apk.outputStream().use { output -> input.copyTo(output) }
                    }
                } finally {
                    connection.disconnect()
                }
                if (!apk.isFile || apk.length() < 100_000) {
                    apk.delete()
                    error("קובץ העדכון שהתקבל אינו תקין")
                }
                apk
            }
            Handler(context.mainLooper).post {
                result.fold(
                    onSuccess = { apk ->
                        try {
                            if (Build.VERSION.SDK_INT >= 26 && !appContext.packageManager.canRequestPackageInstalls()) {
                                val settingsIntent = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${appContext.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                appContext.startActivity(settingsIntent)
                                callback(Result.failure(IllegalStateException("יש לאשר התקנה ממקור זה בהגדרות וללחוץ שוב.")))
                                return@post
                            }
                            val uri = FileProvider.getUriForFile(
                                appContext,
                                "${appContext.packageName}.fileprovider",
                                apk
                            )
                            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/vnd.android.package-archive")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            appContext.startActivity(installIntent)
                            callback(Result.success("נפתח מסך התקנת העדכון"))
                        } catch (e: Exception) {
                            callback(Result.failure(e))
                        }
                    },
                    onFailure = { callback(Result.failure(it)) }
                )
            }
        }
    }
}
