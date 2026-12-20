package com.example.data

import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.AiUpdateEvaluator
import com.darkmask.core.MainAiUpdateBehavior
import com.darkmask.core.StoreValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UpdateVerificationReport(
    val configValid: Boolean,
    val validationError: String? = null,
    val simulatedInstalledVersionCode: Int,
    val expectedBehavior: MainAiUpdateBehavior,
    val behaviorSummary: String,
    val urlChecked: Boolean = false,
    val urlReachable: Boolean? = null,
    val httpStatusCode: Int? = null,
    val contentType: String? = null,
    val contentLengthBytes: Long? = null,
    val finalUrl: String? = null,
    val warningMessage: String? = null,
    val networkError: String? = null,
    val checkedAt: Long = System.currentTimeMillis()
) {
  val isOverallReady: Boolean
    get() = configValid && (urlReachable != false) && networkError == null
}

/**
 * Verifies a candidate [AiUpdateConfig] locally and optionally probes the HTTPS APK download
 * URL using OkHttp (HEAD with Range GET fallback). Never claims a URL is downloadable if the
 * server responds with an error or is unreachable offline.
 */
class UpdateConfigVerifier(
    private val httpClient: OkHttpClient = defaultClient()
) {

  suspend fun verify(
      config: AiUpdateConfig,
      installedVersionCode: Int
  ): UpdateVerificationReport = withContext(Dispatchers.IO) {
    val behavior = AiUpdateEvaluator.evaluate(config, installedVersionCode)
    val summary = describeBehavior(behavior, config, installedVersionCode)
    val validationError = StoreValidators.validateAiUpdate(config, forPublish = false)

    if (validationError != null) {
      return@withContext UpdateVerificationReport(
          configValid = false,
          validationError = validationError,
          simulatedInstalledVersionCode = installedVersionCode,
          expectedBehavior = behavior,
          behaviorSummary = summary
      )
    }

    val url = config.apkDownloadUrl.trim()
    if (url.isEmpty()) {
      return@withContext UpdateVerificationReport(
          configValid = true,
          simulatedInstalledVersionCode = installedVersionCode,
          expectedBehavior = behavior,
          behaviorSummary = summary,
          urlChecked = false,
          warningMessage = if (config.enabled) {
            "No APK download URL configured. Publishing requires a verified https:// URL."
          } else {
            "Update is disabled. Add a direct https:// Main AI APK URL before publishing."
          }
      )
    }

    probeUrl(url, config, installedVersionCode, behavior, summary)
  }

  private fun probeUrl(
      url: String,
      config: AiUpdateConfig,
      installedVersionCode: Int,
      behavior: MainAiUpdateBehavior,
      summary: String
  ): UpdateVerificationReport {
    return try {
      val headResponse = executeRequest(url, useRangeGet = false)
      val responseMeta = if (headResponse.code == 403 || headResponse.code == 405 || headResponse.code == 501) {
        headResponse.close()
        executeRequest(url, useRangeGet = true)
      } else {
        headResponse
      }

      responseMeta.use { resp ->
        val code = resp.code
        val contentType = resp.header("Content-Type").orEmpty().trim()
        val contentLength = resp.header("Content-Length")?.toLongOrNull()
            ?: parseContentRangeTotal(resp.header("Content-Range"))
        val finalUrl = resp.request.url.toString()
        val ok = code in 200..299 || code == 206
        val warning = buildUrlWarning(finalUrl, contentType, ok, config)

        UpdateVerificationReport(
            configValid = true,
            simulatedInstalledVersionCode = installedVersionCode,
            expectedBehavior = behavior,
            behaviorSummary = summary,
            urlChecked = true,
            urlReachable = ok,
            httpStatusCode = code,
            contentType = contentType.ifBlank { null },
            contentLengthBytes = contentLength?.takeIf { it > 0L },
            finalUrl = finalUrl,
            warningMessage = warning,
            networkError = if (!ok) "Server returned HTTP $code for the APK download URL." else null
        )
      }
    } catch (io: IOException) {
      UpdateVerificationReport(
          configValid = true,
          simulatedInstalledVersionCode = installedVersionCode,
          expectedBehavior = behavior,
          behaviorSummary = summary,
          urlChecked = true,
          urlReachable = false,
          networkError = "Unable to reach URL (offline or host error): ${io.localizedMessage ?: io.javaClass.simpleName}"
      )
    } catch (t: Throwable) {
      UpdateVerificationReport(
          configValid = true,
          simulatedInstalledVersionCode = installedVersionCode,
          expectedBehavior = behavior,
          behaviorSummary = summary,
          urlChecked = true,
          urlReachable = false,
          networkError = "URL verification error: ${t.localizedMessage ?: t.javaClass.simpleName}"
      )
    }
  }

  private fun executeRequest(url: String, useRangeGet: Boolean) = httpClient.newCall(
      Request.Builder()
          .url(url)
          .apply {
            if (useRangeGet) {
              get()
              header("Range", "bytes=0-0")
            } else {
              head()
            }
          }
          .header("User-Agent", "DarkMaskAI-AdminVerifier/1.5")
          .build()
  ).execute()

  private fun buildUrlWarning(
      finalUrl: String,
      contentType: String,
      ok: Boolean,
      config: AiUpdateConfig
  ): String? {
    if (!ok) return null
    val lowerUrl = finalUrl.lowercase(Locale.US)
    val lowerType = contentType.lowercase(Locale.US)
    return when {
      lowerType.contains("text/html") ->
        "Warning: Server returned HTML (a web page), not a direct APK file. Main AI in-app downloaders need a direct .apk URL (e.g., GitHub Releases asset)."
      lowerUrl.endsWith(".zip") || lowerUrl.contains(".zip/") ->
        "Warning: URL points to a .zip archive instead of an installable .apk file."
      lowerUrl.endsWith("/file") ->
        "Warning: URL looks like a file-hosting landing page (/file) rather than a direct .apk download."
      !lowerType.contains("android.package-archive") &&
          !lowerType.contains("octet-stream") &&
          !lowerUrl.contains(".apk") ->
        "Note: Content-Type is '${contentType.ifBlank { "unknown" }}'. Confirm this URL serves the installable Main AI APK."
      config.apkFileName.isBlank() ->
        "URL responded HTTP 2xx. Optionally inspect the local Main AI .apk below to record SHA-256 metadata."
      else -> null
    }
  }

  private fun parseContentRangeTotal(header: String?): Long? {
    if (header.isNullOrBlank()) return null
    val slash = header.lastIndexOf('/')
    if (slash < 0 || slash == header.lastIndex) return null
    return header.substring(slash + 1).trim().toLongOrNull()
  }

  companion object {
    fun describeBehavior(
        behavior: MainAiUpdateBehavior,
        config: AiUpdateConfig,
        installedVersionCode: Int
    ): String = when (behavior) {
      MainAiUpdateBehavior.DISABLED ->
        "Update is disabled — Main AI shows no prompt or notification."
      MainAiUpdateBehavior.UP_TO_DATE ->
        "Installed versionCode $installedVersionCode >= latest ${config.latestVersionCode} — no prompt shown."
      MainAiUpdateBehavior.OPTIONAL_UPDATE ->
        "Installed versionCode $installedVersionCode < latest ${config.latestVersionCode} — non-blocking Optional Update prompt shown."
      MainAiUpdateBehavior.MANDATORY_UPDATE ->
        "Installed versionCode $installedVersionCode < latest ${config.latestVersionCode} — blocking Mandatory Update screen enforced."
    }

    fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
  }
}
