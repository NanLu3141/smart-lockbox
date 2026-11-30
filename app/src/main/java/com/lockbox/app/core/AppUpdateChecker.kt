package com.lockbox.app.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateCheckResult(
    val hasUpdate: Boolean,
    val latestVersion: String,
    val message: String,
    val downloadUrl: String?,
)

object AppUpdateChecker {
    private const val REPO = "NanLu3141/smart-lockbox"
    private const val RELEASES_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val COMMITS_API = "https://api.github.com/repos/$REPO/commits/main"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatestUpdate(
        currentVersion: String,
        isKaoyanEdition: Boolean,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(RELEASES_API)
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("User-Agent", "SmartLockbox-Android")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext checkLatestCommit(currentVersion)
                }
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult(
                        hasUpdate = false,
                        latestVersion = currentVersion,
                        message = "检测失败（HTTP ${resp.code}），可前往 GitHub 查看。",
                        downloadUrl = "https://github.com/$REPO/releases",
                    )
                }
                val obj = JSONObject(resp.body?.string().orEmpty())
                val tag = obj.optString("tag_name", currentVersion)
                val htmlUrl = obj.optString("html_url", "https://github.com/$REPO/releases")
                val assets = obj.optJSONArray("assets")
                var matchedApkUrl: String? = null
                if (assets != null) {
                    val targetKeyword = if (isKaoyanEdition) "kaoyan" else "standard"
                    var anyApkUrl: String? = null
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.optString("name", "").lowercase()
                        val dl = a.optString("browser_download_url", "")
                        if (name.endsWith(".apk") && dl.isNotBlank()) {
                            if (anyApkUrl == null) anyApkUrl = dl
                            if (name.contains(targetKeyword)) {
                                matchedApkUrl = dl
                                break
                            }
                        }
                    }
                    if (matchedApkUrl == null) matchedApkUrl = anyApkUrl
                }
                val newer = isNewerVersion(tag, currentVersion)
                if (newer) {
                    UpdateCheckResult(
                        hasUpdate = true,
                        latestVersion = tag,
                        message = "发现新版本 $tag（当前 v$currentVersion）\n直接覆盖安装即可保留全部设置、人设与锁局进度。",
                        downloadUrl = matchedApkUrl ?: htmlUrl,
                    )
                } else {
                    UpdateCheckResult(
                        hasUpdate = false,
                        latestVersion = tag,
                        message = "当前已是最新版本（v$currentVersion）。",
                        downloadUrl = htmlUrl,
                    )
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult(
                hasUpdate = false,
                latestVersion = currentVersion,
                message = "检测更新失败：${e.message}\n可手动打开 GitHub 仓库查看。",
                downloadUrl = "https://github.com/$REPO/releases",
            )
        }
    }

    private fun checkLatestCommit(currentVersion: String): UpdateCheckResult {
        return try {
            val req = Request.Builder()
                .url(COMMITS_API)
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("User-Agent", "SmartLockbox-Android")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return UpdateCheckResult(
                        hasUpdate = false,
                        latestVersion = currentVersion,
                        message = "暂未发布正式 Release，请前往 GitHub Actions 下载最新构建包。",
                        downloadUrl = "https://github.com/$REPO/actions",
                    )
                }
                val obj = JSONObject(resp.body?.string().orEmpty())
                val sha = obj.optString("sha", "").take(7)
                val dateStr = obj.optJSONObject("commit")
                    ?.optJSONObject("committer")
                    ?.optString("date", "")
                    ?.take(10)
                    .orEmpty()
                UpdateCheckResult(
                    hasUpdate = false,
                    latestVersion = sha.ifBlank { currentVersion },
                    message = "暂未发布正式 Release；主分支最新提交：$sha ($dateStr)\n可前往 GitHub Actions 下载最新构建包（覆盖安装保留全部设置）。",
                    downloadUrl = "https://github.com/$REPO/actions",
                )
            }
        } catch (_: Exception) {
            UpdateCheckResult(
                hasUpdate = false,
                latestVersion = currentVersion,
                message = "暂未发布正式 Release，可前往 GitHub Actions 查看最新构建。",
                downloadUrl = "https://github.com/$REPO/actions",
            )
        }
    }

    private fun isNewerVersion(remoteRaw: String, currentRaw: String): Boolean {
        val rParts = remoteRaw.trim().trimStart('v', 'V').split('.').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val cParts = currentRaw.trim().trimStart('v', 'V').split('.').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
