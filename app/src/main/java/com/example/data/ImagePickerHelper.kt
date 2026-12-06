package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

object ImagePickerHelper {
    suspend fun encodeUriToDataUri(context: Context, uri: Uri, maxDimension: Int = 640): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxDimension * 2 ||
                    bounds.outHeight / sampleSize > maxDimension * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: return@withContext Result.failure(IllegalArgumentException("Invalid image format"))

                val scale = min(
                    1f,
                    min(maxDimension.toFloat() / decoded.width, maxDimension.toFloat() / decoded.height)
                )
                val resized = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }

                var quality = 72
                var jpegBytes: ByteArray
                do {
                    val out = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    jpegBytes = out.toByteArray()
                    quality -= 12
                } while (jpegBytes.size > 95_000 && quality >= 24)

                if (resized !== decoded) decoded.recycle()
                resized.recycle()

                val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                val dataUri = "data:image/jpeg;base64,$base64"
                if (dataUri.length > 145_000) {
                    Result.failure(IllegalArgumentException("Image is too large even after compression"))
                } else {
                    Result.success(dataUri)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
