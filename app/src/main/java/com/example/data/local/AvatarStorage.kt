package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object AvatarStorage {
    private const val AVATAR_DIR = "ai_avatars"
    private const val CHAT_IMAGE_DIR = "chat_images"
    private const val CHAT_AUDIO_DIR = "chat_audio"
    private const val CHAT_WALLPAPER_DIR = "chat_wallpapers"
    private const val VIRTUAL_HOME_DIR = "virtual_home"

    suspend fun copyPickedVirtualHomePhoto(
        context: Context,
        sourceUri: Uri,
        prefix: String,
        maxDimension: Int = 1280
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmapFromUri(context, sourceUri, maxDimension)
                ?: return@withContext null
            try {
                val dir = File(context.filesDir, VIRTUAL_HOME_DIR).apply { mkdirs() }
                val dest = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
                dest.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                dest.absolutePath
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    suspend fun saveVirtualHomePng(
        context: Context,
        bitmap: Bitmap,
        prefix: String
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, VIRTUAL_HOME_DIR).apply { mkdirs() }
            val dest = File(dir, "${prefix}_${UUID.randomUUID()}.png")
            dest.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            dest.absolutePath
        }.getOrNull()
    }

    suspend fun deleteVirtualHomeFileIfOwned(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == VIRTUAL_HOME_DIR) {
                file.delete()
            }
        }
    }

    suspend fun copyPickedAvatarToInternal(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, AVATAR_DIR).apply { mkdirs() }
                val dest = File(dir, "avatar_${UUID.randomUUID()}.jpg")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                dest.absolutePath
            }.getOrNull()
        }

    suspend fun deleteAvatarFileIfOwned(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == AVATAR_DIR) {
                file.delete()
            }
        }
    }

    suspend fun copyPickedChatImageToInternal(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int = 1280
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmapFromUri(context, sourceUri, maxDimension)
                ?: return@withContext null
            try {
                val dir = File(context.filesDir, CHAT_IMAGE_DIR).apply { mkdirs() }
                val dest = File(dir, "img_${UUID.randomUUID()}.jpg")
                dest.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                dest.absolutePath
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    fun loadScaledBitmapForAi(path: String?, maxDimension: Int = 1024): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxDimension && longest > 0) {
                        val scale = maxDimension.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            max(1, (w * scale).roundToInt()),
                            max(1, (h * scale).roundToInt())
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                decodeSampledBitmapFromFile(file.absolutePath, maxDimension)
            }
        }.getOrNull()
    }

    fun encodeImageFileToBase64(
        path: String?,
        maxDimension: Int = 1024,
        jpegQuality: Int = 82
    ): String? {
        val bitmap = loadScaledBitmapForAi(path, maxDimension) ?: return null
        return try {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun deleteChatImageIfOwned(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == CHAT_IMAGE_DIR) {
                file.delete()
            }
        }
    }

    fun createChatAudioFile(context: Context): File {
        val dir = File(context.filesDir, CHAT_AUDIO_DIR).apply { mkdirs() }
        return File(dir, "voice_${UUID.randomUUID()}.m4a")
    }

    suspend fun deleteChatAudioIfOwned(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == CHAT_AUDIO_DIR) {
                file.delete()
            }
        }
    }

    fun encodeAudioFileToBase64(path: String?, maxBytes: Int = 6_000_000): String? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val len = file.length()
        if (len <= 0L || len > maxBytes) return null
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    suspend fun encodeChatAudioToCloudDataUri(
        path: String?,
        maxChars: Int = 360_000
    ): String? = withContext(Dispatchers.IO) {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return@withContext null
        if (clean.startsWith("data:audio/", ignoreCase = true)) {
            return@withContext if (clean.length <= maxChars + 64) clean else null
        }
        val file = File(clean)
        if (!file.exists() || !file.isFile) return@withContext null
        val rawBytes = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
        if (rawBytes.isEmpty()) return@withContext null
        val encoded = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
        val uri = "data:audio/mp4;base64,$encoded"
        uri.takeIf { it.length <= maxChars + 64 }
    }

    suspend fun copyPickedChatWallpaperToInternal(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int = 2048
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmapFromUri(context, sourceUri, maxDimension)
                ?: return@withContext null
            try {
                val dir = File(context.filesDir, CHAT_WALLPAPER_DIR).apply { mkdirs() }
                val dest = File(dir, "wallpaper_${UUID.randomUUID()}.jpg")
                dest.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                dest.absolutePath
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    suspend fun deleteChatWallpaperIfOwned(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == CHAT_WALLPAPER_DIR) {
                file.delete()
            }
        }
    }

    fun encodeFileToSyncBase64(
        path: String?,
        maxDimension: Int = 360,
        maxChars: Int = 240_000,
        preserveTransparencyPng: Boolean = false
    ): String? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        var dim = maxDimension
        while (dim >= 64) {
            val bitmap = loadScaledBitmapForAi(path, dim) ?: return null
            val encoded = compressBitmapToBase64(bitmap, maxChars, preserveTransparencyPng)
            bitmap.recycle()
            if (encoded != null) return encoded
            dim = (dim * 0.65f).roundToInt()
        }
        return null
    }

    private fun compressBitmapToBase64(
        bitmap: Bitmap,
        maxChars: Int,
        preserveTransparencyPng: Boolean = false
    ): String? {
        if (preserveTransparencyPng) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxChars) return encoded
        } else {
            for (quality in listOf(84, 70, 56, 40)) {
                val baos = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxChars) return encoded
            }
        }
        return null
    }

    suspend fun saveSyncBase64ToFile(
        context: Context,
        base64: String?,
        subDir: String,
        fileNamePrefix: String,
        isPng: Boolean = false,
        extensionOverride: String? = null
    ): String? = withContext(Dispatchers.IO) {
        if (base64.isNullOrBlank()) return@withContext null
        runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return@withContext null
            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val ext = extensionOverride ?: if (isPng) "png" else "jpg"
            val dest = File(dir, "${fileNamePrefix}.$ext")
            dest.writeBytes(bytes)
            dest.absolutePath
        }.getOrNull()
    }

    fun encodeAvatarForCloudDataUri(
        path: String?,
        maxDimension: Int = 256,
        maxChars: Int = 120_000
    ): String? {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("data:image/", ignoreCase = true)
        ) {
            return clean
        }
        val encoded = encodeFileToSyncBase64(
            path = clean,
            maxDimension = maxDimension,
            maxChars = maxChars,
            preserveTransparencyPng = false
        ) ?: return null
        return "data:image/jpeg;base64,$encoded"
    }

    suspend fun encodeAnyImageToCloudDataUri(
        context: Context,
        source: String?,
        maxDimension: Int = 960,
        maxChars: Int = 420_000
    ): String? = withContext(Dispatchers.IO) {
        val clean = source?.trim()?.takeIf { it.isNotBlank() } ?: return@withContext null
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext if (clean.length <= maxChars + 64) clean else null
        }
        if (clean.startsWith("data:image/", ignoreCase = true)) {
            if (clean.length <= maxChars + 64) return@withContext clean
            val commaIdx = clean.indexOf(',')
            if (commaIdx in 0 until clean.lastIndex) {
                val rawBytes = runCatching {
                    Base64.decode(clean.substring(commaIdx + 1), Base64.DEFAULT)
                }.getOrNull()
                if (rawBytes != null && rawBytes.isNotEmpty()) {
                    var dim = maxDimension
                    while (dim >= 64) {
                        val decoded = runCatching {
                            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        }.getOrNull() ?: return@withContext null
                        val scaled = scaleDownIfNeeded(decoded, dim)
                        val encoded = compressBitmapToBase64(scaled, maxChars, preserveTransparencyPng = false)
                        scaled.recycle()
                        if (encoded != null) {
                            return@withContext "data:image/jpeg;base64,$encoded"
                        }
                        dim = (dim * 0.70f).roundToInt()
                    }
                }
            }
            return@withContext null
        }
        if (clean.startsWith("content://", ignoreCase = true) ||
            clean.startsWith("file://", ignoreCase = true)
        ) {
            val uri = runCatching { Uri.parse(clean) }.getOrNull() ?: return@withContext null
            var dim = maxDimension
            while (dim >= 96) {
                val bitmap = runCatching {
                    decodeScaledBitmapFromUri(context, uri, dim)
                }.getOrNull() ?: return@withContext null
                val encoded = compressBitmapToBase64(bitmap, maxChars, preserveTransparencyPng = false)
                bitmap.recycle()
                if (encoded != null) {
                    return@withContext "data:image/jpeg;base64,$encoded"
                }
                dim = (dim * 0.70f).roundToInt()
            }
            return@withContext null
        }
        encodeAvatarForCloudDataUri(
            path = clean,
            maxDimension = maxDimension,
            maxChars = maxChars
        )
    }

    const val SYNC_DIR_AVATARS = AVATAR_DIR
    const val SYNC_DIR_CHAT_IMAGES = CHAT_IMAGE_DIR
    const val SYNC_DIR_CHAT_AUDIO = CHAT_AUDIO_DIR
    const val SYNC_DIR_WALLPAPERS = CHAT_WALLPAPER_DIR
    const val SYNC_DIR_VIRTUAL_HOME = VIRTUAL_HOME_DIR

    suspend fun decodeCloudDataUriToFile(
        context: Context,
        source: String?,
        subDir: String,
        fileNamePrefix: String
    ): String? = withContext(Dispatchers.IO) {
        val clean = source?.trim()?.takeIf { it.isNotBlank() } ?: return@withContext null
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext clean
        }
        val (extOverride, isPng, rawBase64) = when {
            clean.startsWith("data:audio/", ignoreCase = true) -> {
                val commaIdx = clean.indexOf(',')
                if (commaIdx < 0 || commaIdx >= clean.lastIndex) return@withContext null
                val header = clean.substring(0, commaIdx).lowercase()
                val ext = when {
                    header.contains("aac") -> "aac"
                    header.contains("wav") -> "wav"
                    header.contains("mpeg") || header.contains("mp3") -> "mp3"
                    else -> "m4a"
                }
                Triple(ext, false, clean.substring(commaIdx + 1))
            }
            clean.startsWith("data:image/", ignoreCase = true) -> {
                val commaIdx = clean.indexOf(',')
                if (commaIdx < 0 || commaIdx >= clean.lastIndex) return@withContext null
                val header = clean.substring(0, commaIdx).lowercase()
                Triple(null, header.contains("png"), clean.substring(commaIdx + 1))
            }
            else -> Triple(null, false, clean)
        }
        saveSyncBase64ToFile(
            context = context,
            base64 = rawBase64,
            subDir = subDir,
            fileNamePrefix = fileNamePrefix,
            isPng = isPng,
            extensionOverride = extOverride
        )
    }

    suspend fun clearAllUserMediaForAccountSwitch(context: Context) = withContext(Dispatchers.IO) {
        listOf(AVATAR_DIR, CHAT_IMAGE_DIR, CHAT_AUDIO_DIR, CHAT_WALLPAPER_DIR, VIRTUAL_HOME_DIR).forEach { dirName ->
            runCatching {
                File(context.filesDir, dirName).deleteRecursively()
            }
        }
    }

    private fun decodeScaledBitmapFromUri(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val longest = max(w, h)
                if (longest > maxDimension && longest > 0) {
                    val scale = maxDimension.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        max(1, (w * scale).roundToInt()),
                        max(1, (h * scale).roundToInt())
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        }
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: return null
        return scaleDownIfNeeded(decoded, maxDimension)
    }

    private fun decodeSampledBitmapFromFile(path: String, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
        return scaleDownIfNeeded(decoded, maxDimension)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        if (longest > maxDimension && maxDimension > 0) {
            while (longest / (inSampleSize * 2) >= maxDimension) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension || longest <= 0) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetW = max(1, (bitmap.width * scale).roundToInt())
        val targetH = max(1, (bitmap.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) {
            bitmap.recycle()
        }
        return scaled
    }
}
