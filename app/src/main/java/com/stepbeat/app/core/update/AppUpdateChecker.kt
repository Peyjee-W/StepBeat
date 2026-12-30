package com.stepbeat.app.core.update

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String,
)

object AppUpdateChecker {

    private const val GITHUB_LATEST_API = "https://api.github.com/repos/Peyjee-W/StepBeat/releases/latest"
    private const val GITHUB_RELEASES_PAGE = "https://github.com/Peyjee-W/StepBeat/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    fun getCurrentVersionName(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.trim()?.removePrefix("v")?.removePrefix("V") ?: "3.1.1"
        }.getOrDefault("3.1.1")
    }

    /**
     * 先尝试请求 GitHub Releases API（全球最新），失败时降级请求云端后端 /api/app-version（国内直连稳定）。
     * 离线或网络异常时静默返回 null，绝不打扰楼梯间离线训练。
     */
    suspend fun checkForUpdate(
        context: Context,
        serverBaseUrl: String,
    ): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val current = getCurrentVersionName(context)

        val candidate = fetchFromGithub(current)
            ?: fetchFromCloudServer(serverBaseUrl, current)
            ?: return@withContext null

        if (isNewerVersion(candidate.latestVersion, current)) candidate else null
    }

    private fun fetchFromGithub(currentVersion: String): AppUpdateInfo? = runCatching {
        val req = Request.Builder()
            .url(GITHUB_LATEST_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "StepBeat-Android/$currentVersion")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return null
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
            if (tag.isBlank()) return null
            val htmlUrl = json.optString("html_url", GITHUB_RELEASES_PAGE).ifBlank { GITHUB_RELEASES_PAGE }
            val notes = json.optString("body", "").trim().ifBlank { "优化体验并修复已知问题，建议升级体验最新版本。" }

            var apkUrl = htmlUrl
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val item = assets.optJSONObject(i) ?: continue
                    val name = item.optString("name", "")
                    val url = item.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        apkUrl = url
                        break
                    }
                }
            }
            AppUpdateInfo(
                latestVersion = tag,
                currentVersion = currentVersion,
                releaseNotes = notes,
                downloadUrl = apkUrl,
                releasePageUrl = htmlUrl,
            )
        }
    }.getOrNull()

    private fun fetchFromCloudServer(serverBaseUrl: String, currentVersion: String): AppUpdateInfo? = runCatching {
        val base = serverBaseUrl.trim().trimEnd('/')
        if (base.isBlank()) return null
        val req = Request.Builder()
            .url("$base/api/app-version")
            .header("User-Agent", "StepBeat-Android/$currentVersion")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return null
            val json = JSONObject(body)
            val latest = json.optString("latestVersion", "").trim().removePrefix("v").removePrefix("V")
            if (latest.isBlank()) return null
            val notes = json.optString("releaseNotes", "").trim().ifBlank { "发现新版本，建议升级体验最新功能。" }
            val dl = json.optString("downloadUrl", GITHUB_RELEASES_PAGE).ifBlank { GITHUB_RELEASES_PAGE }
            val page = json.optString("releasePageUrl", GITHUB_RELEASES_PAGE).ifBlank { GITHUB_RELEASES_PAGE }
            AppUpdateInfo(
                latestVersion = latest,
                currentVersion = currentVersion,
                releaseNotes = notes,
                downloadUrl = dl,
                releasePageUrl = page,
            )
        }
    }.getOrNull()

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val a = latest.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return false
    }
}
