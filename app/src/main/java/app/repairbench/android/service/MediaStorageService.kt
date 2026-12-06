package app.repairbench.android.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class MediaStorageService(private val context: Context) {

    private val mediaRoot: File
        get() = File(context.filesDir, "media").apply { mkdirs() }

    private val photosDir: File
        get() = File(mediaRoot, "photos").apply { mkdirs() }

    private val signaturesDir: File
        get() = File(mediaRoot, "signatures").apply { mkdirs() }

    fun resolveRelativePath(relativePath: String): File {
        return File(mediaRoot, relativePath.removePrefix("media/"))
    }

    /**
     * Imports and compresses an image from a content Uri or local File.
     * Strips GPS EXIF metadata automatically because re-encoding Bitmap creates a clean file.
     * Writes atomically via temp file + rename.
     */
    suspend fun saveCompressedPhoto(
        sourceUri: Uri,
        highResolution: Boolean
    ): String? = withContext(Dispatchers.IO) {
        val maxEdge = if (highResolution) 2560 else 1600
        val decoded = decodeSampledAndOrientedBitmap(sourceUri, maxEdge) ?: return@withContext null
        try {
            saveBitmapAsPhoto(decoded, maxEdge)
        } finally {
            decoded.recycle()
        }
    }

    suspend fun saveCompressedPhotoFile(
        sourceFile: File,
        highResolution: Boolean
    ): String? = withContext(Dispatchers.IO) {
        val maxEdge = if (highResolution) 2560 else 1600
        val uri = Uri.fromFile(sourceFile)
        val decoded = decodeSampledAndOrientedBitmap(uri, maxEdge) ?: return@withContext null
        try {
            saveBitmapAsPhoto(decoded, maxEdge)
        } finally {
            decoded.recycle()
        }
    }

    private fun saveBitmapAsPhoto(bitmap: Bitmap, maxEdge: Int): String? {
        val resized = scaleDownIfNeeded(bitmap, maxEdge)
        val useWebp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val ext = if (useWebp) "webp" else "jpg"
        val fileName = "photo_${UUID.randomUUID().toString().take(12)}.$ext"
        val target = File(photosDir, fileName)
        val temp = File(photosDir, "$fileName.tmp")
        return try {
            FileOutputStream(temp).use { fos ->
                if (useWebp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    resized.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, fos)
                } else {
                    resized.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                fos.flush()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            "photos/$fileName"
        } catch (_: Exception) {
            temp.delete()
            null
        } finally {
            if (resized !== bitmap) resized.recycle()
        }
    }

    suspend fun saveShopLogo(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        val decoded = decodeSampledAndOrientedBitmap(sourceUri, 512) ?: return@withContext null
        val resized = scaleDownIfNeeded(decoded, 512)
        val target = File(mediaRoot, "logo.png")
        val temp = File(mediaRoot, "logo.png.tmp")
        return@withContext try {
            FileOutputStream(temp).use { fos ->
                resized.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            "logo.png"
        } catch (_: Exception) {
            temp.delete()
            null
        } finally {
            if (resized !== decoded) resized.recycle()
            decoded.recycle()
        }
    }

    suspend fun saveSignatureBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        val fileName = "sig_${UUID.randomUUID().toString().take(12)}.png"
        val target = File(signaturesDir, fileName)
        val temp = File(signaturesDir, "$fileName.tmp")
        return@withContext try {
            FileOutputStream(temp).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            "signatures/$fileName"
        } catch (_: Exception) {
            temp.delete()
            null
        }
    }

    private fun decodeSampledAndOrientedBitmap(uri: Uri, maxEdge: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / (sampleSize * 2) >= maxEdge) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = openStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val rotation = readExifRotation(uri)
            if (rotation == 0) {
                raw
            } else {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                if (rotated !== raw) raw.recycle()
                rotated
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun openStream(uri: Uri) = uri.path?.takeIf { uri.scheme == "file" }?.let { path ->
        File(path).inputStream()
    } ?: context.contentResolver.openInputStream(uri)

    private fun readExifRotation(uri: Uri): Int {
        return try {
            val filePath = uri.path?.takeIf { uri.scheme == "file" }
            val exif = if (filePath != null) {
                ExifInterface(filePath)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                openStream(uri)?.use { ExifInterface(it) }
            } else {
                null
            } ?: return 0
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.2f GB", gb)
        }
    }
}
