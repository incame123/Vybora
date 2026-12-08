package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedMediaResult(
    val uri: Uri,
    val displayName: String,
)

object MediaStoreHelper {

    private const val MIN_REQUIRED_BYTES = 20L * 1024L * 1024L // 20 MB safety threshold

    fun hasSufficientStorage(context: Context): Boolean {
        return runCatching {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes >= MIN_REQUIRED_BYTES
        }.getOrDefault(true)
    }

    fun getCacheSizeBytes(context: Context): Long {
        fun dirSize(file: File?): Long {
            if (file == null || !file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        return dirSize(context.cacheDir) + dirSize(context.externalCacheDir)
    }

    suspend fun clearAppCache(context: Context) = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun timestampName(prefix: String, extension: String): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "${prefix}_${fmt.format(Date())}.$extension"
    }

    /**
     * Atomically writes a JPEG to MediaStore Pictures/VYBORA using IS_PENDING so partial files
     * never pollute the user's Gallery.
     */
    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "VYBORA",
        jpegQuality: Int = 92,
    ): Result<SavedMediaResult> = withContext(Dispatchers.IO) {
        if (!hasSufficientStorage(context)) {
            return@withContext Result.failure(IllegalStateException("Low device storage. Free up space before saving."))
        }
        val displayName = timestampName(prefix, "jpg")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VYBORA")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore image entry."))
            resolver.openOutputStream(insertedUri)?.use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(70, 100), out)
                if (!ok) throw IllegalStateException("JPEG compression failed.")
            } ?: throw IllegalStateException("Unable to open output stream for saved photo.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(insertedUri, complete, null, null)
            }
            Result.success(SavedMediaResult(insertedUri, displayName))
        } catch (e: Exception) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            Result.failure(e)
        }
    }

    /**
     * Copies a finalized local MP4 file into MediaStore Movies/VYBORA atomically using IS_PENDING.
     */
    suspend fun saveVideoFileToGallery(
        context: Context,
        sourceFile: File,
        prefix: String = "VYBORA_VID",
    ): Result<SavedMediaResult> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Exported video file is empty or missing."))
        }
        if (!hasSufficientStorage(context)) {
            return@withContext Result.failure(IllegalStateException("Low device storage. Free up space before saving."))
        }

        val displayName = timestampName(prefix, "mp4")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/VYBORA")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore video entry."))
            resolver.openOutputStream(insertedUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Unable to open video output stream.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(insertedUri, complete, null, null)
            }
            Result.success(SavedMediaResult(insertedUri, displayName))
        } catch (e: Exception) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            Result.failure(e)
        }
    }

    /**
     * Loads a bitmap from a content URI safely bounded to maxDimension pixels and EXIF-oriented.
     * Re-encoding from Bitmap also strips EXIF/GPS metadata automatically for privacy.
     */
    suspend fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048,
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IllegalArgumentException("Unsupported or unreadable image format.")
            }

            var inSampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / inSampleSize > maxDimension * 2) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: throw IllegalStateException("Could not decode image.")

            val orientation = resolver.openInputStream(uri)?.use {
                runCatching {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
            }

            val currentLongest = maxOf(raw.width, raw.height)
            if (currentLongest > maxDimension) {
                val scale = maxDimension.toFloat() / currentLongest.toFloat()
                matrix.postScale(scale, scale)
            }

            if (matrix.isIdentity) {
                raw
            } else {
                val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                if (transformed !== raw) raw.recycle()
                transformed
            }
        }
    }

    /**
     * Strips EXIF/GPS metadata and guarantees the bitmap fits cleanly within AI payload limits.
     */
    fun prepareBitmapForAiUpload(source: Bitmap, maxDimension: Int = 1280): Bitmap {
        val longest = maxOf(source.width, source.height)
        val scaled = if (longest > maxDimension) {
            val ratio = maxDimension.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                source,
                (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            source
        }
        // Round-trip through JPEG in memory so no EXIF/location tags are retained
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, baos)
        val bytes = baos.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
    }

    fun deleteMediaUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    fun createShareIntent(context: Context, uri: Uri, mimeType: String): Intent {
        val shareUri = if (uri.scheme == "file") {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(requireNotNull(uri.path)),
            )
        } else {
            uri
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
