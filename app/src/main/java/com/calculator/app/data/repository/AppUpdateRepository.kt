package com.calculator.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val publishedDate: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

internal data class ParsedGitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val publishedDate: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean
)

class AppUpdateRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "app_update_prefs"
        private const val KEY_LAST_CHECK_MS = "last_check_timestamp_ms"
        private const val KEY_SKIPPED_VERSION = "skipped_version"
        private const val KEY_CACHED_TAG = "cached_latest_tag"
        private const val KEY_CACHED_TITLE = "cached_latest_title"
        private const val KEY_CACHED_NOTES = "cached_latest_notes"
        private const val KEY_CACHED_PAGE_URL = "cached_release_page_url"
        private const val KEY_CACHED_APK_URL = "cached_apk_download_url"
        private const val KEY_CACHED_PUBLISHED = "cached_published_date"

        // Throttle automatic background startup checks cleanly to once every 12 hours
        private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

        const val GITHUB_RELEASES_API_URL =
            "https://api.github.com/repos/chiragsharma006/CalculatorApp/releases/latest"
        const val GITHUB_RELEASES_PAGE_URL =
            "https://github.com/chiragsharma006/CalculatorApp/releases/latest"

        fun normalizeVersionTag(raw: String): String {
            return raw.trim()
                .removePrefix("v.")
                .removePrefix("V.")
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
        }

        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remoteParts = normalizeVersionTag(remoteTag)
                .split('.')
                .mapNotNull { it.toIntOrNull() }
            val currentParts = normalizeVersionTag(currentVersion)
                .split('.')
                .mapNotNull { it.toIntOrNull() }

            if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }

        internal fun parseGitHubReleaseJson(jsonText: String): ParsedGitHubRelease? {
            return try {
                val json = JSONObject(jsonText)
                val tag = json.optString("tag_name", "").trim()
                if (tag.isEmpty()) return null

                val isDraft = json.optBoolean("draft", false)
                val isPrerelease = json.optBoolean("prerelease", false)
                val name = json.optString("name", "").trim().ifEmpty { tag }
                val rawBody = json.optString("body", "").trim()
                val body = formatReleaseNotes(rawBody).ifEmpty { "Bug fixes and performance improvements." }
                val htmlUrl = json.optString("html_url", GITHUB_RELEASES_PAGE_URL).ifEmpty { GITHUB_RELEASES_PAGE_URL }
                val publishedRaw = json.optString("published_at", "")
                val publishedDate = if (publishedRaw.length >= 10) publishedRaw.substring(0, 10) else ""

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val assetName = asset.optString("name", "")
                        val downloadUrl = asset.optString("browser_download_url", "")
                        if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                            apkUrl = downloadUrl
                            break
                        }
                    }
                }

                ParsedGitHubRelease(
                    tagName = tag,
                    name = name,
                    body = body,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkUrl,
                    publishedDate = publishedDate,
                    isDraft = isDraft,
                    isPrerelease = isPrerelease
                )
            } catch (_: Exception) {
                null
            }
        }

        internal fun formatReleaseNotes(raw: String): String {
            if (raw.isBlank()) return ""
            return raw.lines()
                .mapNotNull { line ->
                    val trimmed = line.trim()
                    when {
                        trimmed.isEmpty() -> null
                        trimmed.startsWith("###") -> trimmed.removePrefix("###").trim()
                        trimmed.startsWith("##") -> trimmed.removePrefix("##").trim()
                        trimmed.startsWith("#") -> trimmed.removePrefix("#").trim()
                        trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ").trim()}"
                        trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ").trim()}"
                        else -> trimmed
                    }
                }
                .joinToString("\n")
        }
    }

    fun getInstalledVersionName(): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.5.1"
        } catch (_: Exception) {
            "1.5.1"
        }
    }

    fun skipVersion(version: String) {
        prefs.edit().putString(KEY_SKIPPED_VERSION, normalizeVersionTag(version)).apply()
    }

    fun getCachedUpdateIfAvailable(): AppUpdateInfo? {
        val currentVersion = getInstalledVersionName()
        val cachedTag = prefs.getString(KEY_CACHED_TAG, null) ?: return null
        val normalizedLatest = normalizeVersionTag(cachedTag)
        if (!isNewerVersion(normalizedLatest, currentVersion)) return null
        if (prefs.getString(KEY_SKIPPED_VERSION, null) == normalizedLatest) return null

        return AppUpdateInfo(
            currentVersion = currentVersion,
            latestVersion = normalizedLatest,
            releaseTitle = prefs.getString(KEY_CACHED_TITLE, normalizedLatest) ?: normalizedLatest,
            releaseNotes = prefs.getString(KEY_CACHED_NOTES, "") ?: "",
            releasePageUrl = prefs.getString(KEY_CACHED_PAGE_URL, GITHUB_RELEASES_PAGE_URL) ?: GITHUB_RELEASES_PAGE_URL,
            apkDownloadUrl = prefs.getString(KEY_CACHED_APK_URL, null),
            publishedDate = prefs.getString(KEY_CACHED_PUBLISHED, "") ?: ""
        )
    }

    suspend fun checkForUpdate(force: Boolean = false): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = getInstalledVersionName()
        val now = System.currentTimeMillis()
        val lastCheck = prefs.getLong(KEY_LAST_CHECK_MS, 0L)

        if (!force && (now - lastCheck) in 0 until CHECK_INTERVAL_MS) {
            val cached = getCachedUpdateIfAvailable()
            return@withContext if (cached != null) {
                UpdateCheckResult.UpdateAvailable(cached)
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        }

        val releaseJson = fetchLatestReleaseJson()
            ?: return@withContext UpdateCheckResult.Error("Unable to reach GitHub. Check your internet connection.")

        val parsed = parseGitHubReleaseJson(releaseJson)
            ?: return@withContext UpdateCheckResult.UpToDate(currentVersion)

        if (parsed.isDraft || parsed.isPrerelease) {
            prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()
            return@withContext UpdateCheckResult.UpToDate(currentVersion)
        }

        val latestNormalized = normalizeVersionTag(parsed.tagName)
        prefs.edit()
            .putLong(KEY_LAST_CHECK_MS, now)
            .putString(KEY_CACHED_TAG, latestNormalized)
            .putString(KEY_CACHED_TITLE, parsed.name)
            .putString(KEY_CACHED_NOTES, parsed.body)
            .putString(KEY_CACHED_PAGE_URL, parsed.htmlUrl)
            .putString(KEY_CACHED_APK_URL, parsed.apkDownloadUrl)
            .putString(KEY_CACHED_PUBLISHED, parsed.publishedDate)
            .apply()

        if (!isNewerVersion(latestNormalized, currentVersion)) {
            return@withContext UpdateCheckResult.UpToDate(currentVersion)
        }

        val skippedVersion = prefs.getString(KEY_SKIPPED_VERSION, null)
        if (!force && skippedVersion == latestNormalized) {
            return@withContext UpdateCheckResult.UpToDate(currentVersion)
        }

        val info = AppUpdateInfo(
            currentVersion = currentVersion,
            latestVersion = latestNormalized,
            releaseTitle = parsed.name,
            releaseNotes = parsed.body,
            releasePageUrl = parsed.htmlUrl,
            apkDownloadUrl = parsed.apkDownloadUrl,
            publishedDate = parsed.publishedDate
        )
        UpdateCheckResult.UpdateAvailable(info)
    }

    private fun fetchLatestReleaseJson(): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(GITHUB_RELEASES_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CalculatorApp-Android")
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                    reader.readText()
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
