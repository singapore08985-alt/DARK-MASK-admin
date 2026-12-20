package com.example.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.darkmask.core.StoreValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

data class InspectedApkInfo(
    val fileName: String,
    val fileSizeBytes: Long,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val sha256: String,
    val rejectionReason: String? = null
) {
  val isAcceptedForMainAi: Boolean
    get() = rejectionReason == null && packageName.isNotBlank() && versionCode > 0

  val formattedSize: String
    get() = ApkInspector.formatBytes(fileSizeBytes)
}

/**
 * Zero-permission local APK metadata inspector using Android Storage Access Framework (SAF).
 * Never requests broad storage permissions and never uploads anything to Firebase Storage
 * (Spark Free plan compatible). Copies the selected URI to a temporary cache file solely to
 * read package metadata and SHA-256, then deletes the temporary file immediately.
 */
object ApkInspector {

  private const val BUFFER_SIZE = 32 * 1024

  suspend fun inspectUri(
      context: Context,
      uri: Uri,
      onProgress: (Float) -> Unit = {}
  ): Result<InspectedApkInfo> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val displayMeta = queryDisplayMeta(resolver, uri)
    val fileName = displayMeta.first.ifBlank { "selected-app.apk" }
    val declaredSize = displayMeta.second

    val tempFile = File(context.cacheDir, "inspect_${System.currentTimeMillis()}.apk")
    try {
      onProgress(0.05f)
      val digest = MessageDigest.getInstance("SHA-256")
      var totalBytes = 0L

      val input = resolver.openInputStream(uri)
          ?: return@withContext Result.failure(
              IllegalStateException("Unable to open the selected APK file.")
          )
      input.use { stream ->
        FileOutputStream(tempFile).use { out ->
          val buffer = ByteArray(BUFFER_SIZE)
          while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            out.write(buffer, 0, read)
            digest.update(buffer, 0, read)
            totalBytes += read
            if (declaredSize > 0L) {
              val fraction = (totalBytes.toFloat() / declaredSize.toFloat()).coerceIn(0f, 1f)
              onProgress(0.05f + fraction * 0.80f)
            }
          }
          out.flush()
        }
      }

      if (totalBytes <= 0L) {
        return@withContext Result.failure(IllegalArgumentException("The selected file is empty."))
      }

      onProgress(0.9f)
      val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
      val packageInfo = readArchivePackageInfo(context.packageManager, tempFile.absolutePath)
          ?: return@withContext Result.failure(
              IllegalArgumentException("Invalid or corrupted APK archive. Unable to parse Android manifest.")
          )

      val pkgName = packageInfo.packageName.orEmpty().trim()
      val versionName = packageInfo.versionName.orEmpty().trim()
      val versionCode = extractVersionCode(packageInfo)
      val rejection = StoreValidators.validateMainAiApkPackage(pkgName)

      onProgress(1.0f)
      Result.success(
          InspectedApkInfo(
              fileName = fileName,
              fileSizeBytes = totalBytes,
              packageName = pkgName,
              versionName = versionName,
              versionCode = versionCode,
              sha256 = sha256,
              rejectionReason = rejection
          )
      )
    } catch (t: Throwable) {
      Result.failure(
          IllegalStateException(t.localizedMessage ?: "Failed to inspect selected APK file.", t)
      )
    } finally {
      runCatching { if (tempFile.exists()) tempFile.delete() }
    }
  }

  private fun queryDisplayMeta(
      resolver: android.content.ContentResolver,
      uri: Uri
  ): Pair<String, Long> {
    var name = ""
    var size = -1L
    runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) {
              val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
              if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx).orEmpty()
              if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
          }
    }
    return name to size
  }

  @Suppress("DEPRECATION")
  private fun readArchivePackageInfo(pm: PackageManager, path: String): PackageInfo? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(0L))
    } else {
      pm.getPackageArchiveInfo(path, 0)
    }
  }

  @Suppress("DEPRECATION")
  private fun extractVersionCode(info: PackageInfo): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      info.longVersionCode.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    } else {
      info.versionCode.coerceAtLeast(0)
    }
  }

  fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
      mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
      kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
      else -> "$bytes B"
    }
  }
}
