package com.darkmask.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.darkmask.core.StoreValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Compresses a buyer-selected payment screenshot (via zero-permission Photo Picker)
 * into a bounded base64 JPEG data URI compatible with Firebase Spark Free RTDB
 * (no Firebase Storage / Blaze plan required).
 */
object StoreImageHelper {

  suspend fun encodeUriToDataUri(
      context: Context,
      uri: Uri,
      maxDimensionPx: Int = 720,
      maxBase64Chars: Int = 260_000
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.contentResolver
      val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
          ?: throw IllegalStateException("Unable to read selected screenshot.")
      if (rawBytes.isEmpty()) throw IllegalArgumentException("Selected screenshot file is empty.")

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalArgumentException("Selected file is not a valid image.")
      }

      var sampleSize = 1
      val maxOrig = max(bounds.outWidth, bounds.outHeight)
      while (maxOrig / sampleSize > maxDimensionPx * 2) {
        sampleSize *= 2
      }

      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
          ?: throw IllegalArgumentException("Unable to decode selected image.")

      val scaled = scaleDownIfNeeded(decoded, maxDimensionPx)
      var quality = 86
      var encoded = ""
      while (quality >= 35) {
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        val candidate = "data:image/jpeg;base64,$b64"
        if (candidate.length <= maxBase64Chars && candidate.length <= StoreValidators.MAX_DATA_IMAGE_CHARS) {
          encoded = candidate
          break
        }
        quality -= 12
      }
      if (scaled !== decoded) scaled.recycle()
      decoded.recycle()

      if (encoded.isEmpty()) {
        throw IllegalArgumentException(
            "Screenshot is too large. Choose a smaller image or paste an https:// screenshot link."
        )
      }
      encoded
    }
  }

  fun decodeDataUriToBitmap(dataUri: String?): Bitmap? {
    if (dataUri.isNullOrBlank()) return null
    val trimmed = dataUri.trim()
    if (!trimmed.startsWith("data:image/", ignoreCase = true)) return null
    val comma = trimmed.indexOf(',')
    if (comma <= 0 || comma == trimmed.lastIndex) return null
    return runCatching {
      val b64 = trimmed.substring(comma + 1).replace("\\s+".toRegex(), "")
      val bytes = Base64.decode(b64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / maxSide.toFloat()
    val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
  }
}
