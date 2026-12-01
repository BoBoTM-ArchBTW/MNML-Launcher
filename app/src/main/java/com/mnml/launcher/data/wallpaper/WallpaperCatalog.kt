package com.mnml.launcher.data.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class WallpaperTarget {
    HOME_ONLY,
    LOCK_SCREEN,
    HOME_AND_LOCK
}

@Immutable
data class BundledWallpaper(
    val id: String,
    val index: Int,
    val assetPath: String
) {
    val displayNumber: String get() = index.toString().padStart(2, '0')
}

/**
 * Curated collection of 20 bundled high-res WebP wallpapers (`assets/wallpapers/wp_01..20.webp`)
 * plus custom photo wallpaper import (`filesDir/custom_wallpaper.webp`) and Lock/Home WallpaperManager support.
 */
object WallpaperCatalog {

    const val CUSTOM_WALLPAPER_PREFIX = "custom:"
    private const val CUSTOM_FILE_NAME = "custom_wallpaper.webp"

    val ALL: List<BundledWallpaper> = (1..20).map { idx ->
        val num = idx.toString().padStart(2, '0')
        BundledWallpaper(
            id = "wp_$num",
            index = idx,
            assetPath = "wallpapers/wp_$num.webp"
        )
    }

    private val thumbCache = ConcurrentHashMap<String, ImageBitmap>()
    private var cachedFullId: String? = null
    private var cachedFullBitmap: ImageBitmap? = null
    private var cachedCustomThumbId: String? = null
    private var cachedCustomThumb: ImageBitmap? = null

    fun isCustomWallpaper(id: String?): Boolean =
        id != null && id.startsWith(CUSTOM_WALLPAPER_PREFIX)

    fun findById(id: String?): BundledWallpaper? =
        if (id.isNullOrBlank()) null else ALL.firstOrNull { it.id == id }

    fun getCachedThumbnail(id: String): ImageBitmap? = thumbCache[id]

    fun getCachedFull(id: String?): ImageBitmap? =
        if (id != null && id == cachedFullId) cachedFullBitmap else null

    private fun customFile(context: Context): File =
        File(context.applicationContext.filesDir, CUSTOM_FILE_NAME)

    suspend fun importCustomWallpaper(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val appCtx = context.applicationContext
                val source = ImageDecoder.createSource(appCtx.contentResolver, uri)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxW = 1440
                    val maxH = 3120
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxW || h > maxH) {
                        val scale = minOf(maxW.toFloat() / w.toFloat(), maxH.toFloat() / h.toFloat())
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val outFile = customFile(appCtx)
                try {
                    outFile.outputStream().use { out ->
                        @Suppress("DEPRECATION")
                        val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            Bitmap.CompressFormat.WEBP
                        }
                        bitmap.compress(fmt, 90, out)
                    }
                } finally {
                    bitmap.recycle()
                }
                val newId = "$CUSTOM_WALLPAPER_PREFIX${System.currentTimeMillis()}"
                cachedFullId = null
                cachedFullBitmap = null
                cachedCustomThumbId = null
                cachedCustomThumb = null
                newId
            }.getOrNull()
        }

    suspend fun loadCustomThumbnail(context: Context, id: String?): ImageBitmap? {
        if (!isCustomWallpaper(id)) return null
        if (id == cachedCustomThumbId && cachedCustomThumb != null) return cachedCustomThumb
        return withContext(Dispatchers.IO) {
            val file = customFile(context)
            if (!file.exists()) return@withContext null
            decodeFileBitmap(file, reqWidth = 240, reqHeight = 420)?.asImageBitmap()?.also {
                cachedCustomThumbId = id
                cachedCustomThumb = it
            }
        }
    }

    suspend fun loadThumbnail(context: Context, wallpaper: BundledWallpaper): ImageBitmap? {
        thumbCache[wallpaper.id]?.let { return it }
        return withContext(Dispatchers.IO) {
            thumbCache[wallpaper.id]?.let { return@withContext it }
            decodeAssetBitmap(context, wallpaper.assetPath, reqWidth = 320, reqHeight = 560)?.asImageBitmap()?.also {
                thumbCache[wallpaper.id] = it
            }
        }
    }

    suspend fun loadFullWallpaper(
        context: Context,
        id: String?,
        reqWidth: Int = 1440,
        reqHeight: Int = 2800
    ): ImageBitmap? {
        if (id.isNullOrBlank()) return null
        if (cachedFullId == id && cachedFullBitmap != null) return cachedFullBitmap
        return withContext(Dispatchers.IO) {
            val bmp = if (isCustomWallpaper(id)) {
                val file = customFile(context)
                if (file.exists()) decodeFileBitmap(file, reqWidth, reqHeight) else null
            } else {
                val wp = findById(id) ?: return@withContext null
                decodeAssetBitmap(context, wp.assetPath, reqWidth = reqWidth, reqHeight = reqHeight)
            }
            bmp?.asImageBitmap()?.also {
                cachedFullId = id
                cachedFullBitmap = it
            }
        }
    }

    /**
     * Applies a bundled or custom photo wallpaper to Android's Lock Screen and/or System Home Screen via [WallpaperManager].
     */
    suspend fun applySystemWallpaper(
        context: Context,
        wallpaperId: String,
        target: WallpaperTarget
    ): Boolean {
        val flags = when (target) {
            WallpaperTarget.HOME_ONLY -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.LOCK_SCREEN -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.HOME_AND_LOCK -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = if (isCustomWallpaper(wallpaperId)) {
                    val file = customFile(context)
                    if (file.exists()) decodeFileBitmap(file, reqWidth = 1440, reqHeight = 3120) else null
                } else {
                    val wp = findById(wallpaperId) ?: return@runCatching false
                    decodeAssetBitmap(context, wp.assetPath, reqWidth = 1440, reqHeight = 3120)
                } ?: return@runCatching false

                try {
                    val wm = WallpaperManager.getInstance(context.applicationContext)
                    wm.setBitmap(bitmap, null, true, flags)
                    true
                } finally {
                    bitmap.recycle()
                }
            }.getOrDefault(false)
        }
    }

    internal fun computeInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun decodeFileBitmap(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(
                    rawWidth = boundsOpts.outWidth,
                    rawHeight = boundsOpts.outHeight,
                    reqWidth = reqWidth,
                    reqHeight = reqHeight
                )
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        }.getOrNull()
    }

    private fun decodeAssetBitmap(
        context: Context,
        assetPath: String,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(
                    rawWidth = boundsOpts.outWidth,
                    rawHeight = boundsOpts.outHeight,
                    reqWidth = reqWidth,
                    reqHeight = reqHeight
                )
            }
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }
}
