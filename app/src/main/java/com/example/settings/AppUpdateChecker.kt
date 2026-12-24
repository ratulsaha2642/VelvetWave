package com.example.settings

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/**
 * Comparable semantic version parsed from app version names or GitHub release tags
 * (e.g., "1.0", "v1.2.3", "2.0.0-beta.1").
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        major.compareTo(other.major).takeIf { it != 0 }?.let { return it }
        minor.compareTo(other.minor).takeIf { it != 0 }?.let { return it }
        patch.compareTo(other.patch).takeIf { it != 0 }?.let { return it }

        val thisPre = preRelease
        val otherPre = other.preRelease
        return when {
            thisPre == null && otherPre == null -> 0
            thisPre == null -> 1 // stable > pre-release
            otherPre == null -> -1
            else -> comparePreRelease(thisPre, otherPre)
        }
    }

    private fun comparePreRelease(a: String, b: String): Int {
        val partsA = a.split('.')
        val partsB = b.split('.')
        val count = minOf(partsA.size, partsB.size)
        for (i in 0 until count) {
            val pa = partsA[i]
            val pb = partsB[i]
            val na = pa.toIntOrNull()
            val nb = pb.toIntOrNull()
            val cmp = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1 // numeric identifiers have lower precedence
                nb != null -> 1
                else -> pa.compareTo(pb)
            }
            if (cmp != 0) return cmp
        }
        return partsA.size.compareTo(partsB.size)
    }

    companion object {
        private val regex = Regex("""^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")

        fun parse(raw: String): SemanticVersion? {
            val match = regex.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotEmpty() }
            return SemanticVersion(major, minor, patch, pre)
        }
    }
}

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val isPreRelease: Boolean,
    val releaseUrl: String,
    val apkAssetName: String? = null,
    val apkDownloadUrl: String? = null,
    val apkSizeBytes: Long = 0L,
    val checksumUrl: String? = null
)

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val checkedAtMs: Long,
        val releaseUrl: String?
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        val release: AppReleaseInfo,
        val checkedAtMs: Long
    ) : UpdateCheckResult

    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks GitHub Releases over HTTPS without third-party networking libraries or
 * REQUEST_INSTALL_PACKAGES. Users always review release notes and download via their browser.
 */
object AppUpdateChecker {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_RESPONSE_BYTES = 256 * 1024 // 256 KB cap for low-RAM safety

    private val repoSegmentRegex = Regex("""^[A-Za-z0-9._-]+$""")
    private val json = Json { ignoreUnknownKeys = true }

    val defaultRepository: String
        get() = normalizeGitHubRepo(BuildConfig.GITHUB_REPO) ?: "ratulsaha2642/VelvetWave"

    fun resolveRepository(configuredInput: String): String {
        return normalizeGitHubRepo(configuredInput) ?: defaultRepository
    }

    fun normalizeGitHubRepo(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val path = when {
            trimmed.startsWith("https://github.com/", ignoreCase = true) -> {
                val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
                if (!uri.scheme.equals("https", ignoreCase = true) ||
                    !uri.host.equals("github.com", ignoreCase = true) ||
                    uri.userInfo != null ||
                    uri.rawQuery != null ||
                    uri.rawFragment != null
                ) {
                    return null
                }
                uri.path.trim('/')
            }
            trimmed.contains("://") -> return null
            else -> trimmed.trim('/')
        }.removeSuffix(".git").trimEnd('/')

        val segments = path.split('/').filter { it.isNotEmpty() }
        if (segments.size != 2) return null
        val owner = segments[0]
        val repo = segments[1]
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        if (!repoSegmentRegex.matches(owner) || !repoSegmentRegex.matches(repo)) return null
        return "$owner/$repo"
    }

    fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://github.com/", ignoreCase = true)) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("github.com", ignoreCase = true) &&
            uri.userInfo == null
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun parseLatestReleaseJson(
        rawJson: String,
        currentVersion: String,
        checkedAtMs: Long = System.currentTimeMillis()
    ): UpdateCheckResult {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return UpdateCheckResult.Error("Received an unreadable response from GitHub.")

        val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tagName.isEmpty() || !isTrustedGitHubUrl(htmlUrl)) {
            return UpdateCheckResult.Error("Release information was incomplete or invalid.")
        }

        val latestSemver = SemanticVersion.parse(tagName)
            ?: return UpdateCheckResult.Error("Latest release tag '$tagName' does not use a version number.")
        val currentSemver = SemanticVersion.parse(currentVersion)
            ?: return UpdateCheckResult.Error("Current app version '$currentVersion' could not be compared.")

        val isPreRelease = root["prerelease"]?.jsonPrimitive?.booleanOrNull == true
        if (latestSemver <= currentSemver) {
            return UpdateCheckResult.UpToDate(
                currentVersion = currentVersion,
                latestVersion = tagName.removePrefix("v").removePrefix("V"),
                checkedAtMs = checkedAtMs,
                releaseUrl = htmlUrl
            )
        }

        val title = root["name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotEmpty() } ?: tagName
        val notes = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .take(4000)
        val publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.substringBefore('T').orEmpty()

        val assets = root["assets"] as? JsonArray
        var bestApkName: String? = null
        var bestApkUrl: String? = null
        var bestApkSize = 0L
        var checksumUrl: String? = null

        assets?.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val url = obj["browser_download_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
            if (!isTrustedGitHubUrl(url)) return@forEach

            val lower = name.lowercase(Locale.US)
            when {
                lower == "sha256sums.txt" -> checksumUrl = url
                lower.endsWith(".apk") && !lower.contains("unsigned") -> {
                    val isPreferredRelease = lower.contains("release")
                    val currentIsPreferred = bestApkName?.lowercase(Locale.US)?.contains("release") == true
                    if (bestApkUrl == null || (isPreferredRelease && !currentIsPreferred)) {
                        bestApkName = name
                        bestApkUrl = url
                        bestApkSize = size
                    }
                }
            }
        }

        return UpdateCheckResult.UpdateAvailable(
            currentVersion = currentVersion,
            release = AppReleaseInfo(
                tagName = tagName,
                versionName = tagName.removePrefix("v").removePrefix("V"),
                title = title,
                notes = notes,
                publishedAt = publishedAt,
                isPreRelease = isPreRelease,
                releaseUrl = htmlUrl,
                apkAssetName = bestApkName,
                apkDownloadUrl = bestApkUrl,
                apkSizeBytes = bestApkSize,
                checksumUrl = checksumUrl
            ),
            checkedAtMs = checkedAtMs
        )
    }

    suspend fun checkForUpdates(
        repositoryInput: String,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = normalizeGitHubRepo(repositoryInput) ?: return@withContext UpdateCheckResult.NotConfigured
        val endpoint = URL("https://api.github.com/repos/$repo/releases/latest")
        var connection: HttpsURLConnection? = null
        try {
            connection = (endpoint.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "VelvetWave/$currentVersion")
            }

            when (val code = connection.responseCode) {
                HttpsURLConnection.HTTP_OK -> {
                    val body = readBoundedUtf8(connection.inputStream)
                        ?: return@withContext UpdateCheckResult.Error("GitHub returned an unexpectedly large response.")
                    parseLatestReleaseJson(body, currentVersion)
                }
                HttpsURLConnection.HTTP_NOT_FOUND ->
                    UpdateCheckResult.Error("No published release found for '$repo'.")
                HttpsURLConnection.HTTP_FORBIDDEN, 429 ->
                    UpdateCheckResult.Error("GitHub rate limit reached. Please try again later.")
                in 300..399 ->
                    UpdateCheckResult.Error("Unexpected redirect from GitHub API.")
                else ->
                    UpdateCheckResult.Error("Unable to check updates right now (HTTP $code).")
            }
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error("No internet connection. Connect to check for updates.")
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Error("Connection timed out while checking GitHub.")
        } catch (_: IOException) {
            UpdateCheckResult.Error("Could not reach GitHub right now.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBoundedUtf8(stream: java.io.InputStream): String? {
        stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_RESPONSE_BYTES) return null
                output.write(buffer, 0, read)
            }
            return output.toString(Charsets.UTF_8.name())
        }
    }
}
