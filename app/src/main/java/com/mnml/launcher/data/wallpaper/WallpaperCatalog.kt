package com.mnml.launcher.data.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
 * with fast subsampled thumbnail caching, full-resolution decoding, and Lock/Home WallpaperManager support.
 */
object WallpaperCatalog {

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

    fun findById(id: String?): BundledWallpaper? =
        if (id.isNullOrBlank()) null else ALL.firstOrNull { it.id == id }

    fun getCachedThumbnail(id: String): ImageBitmap? = thumbCache[id]

    fun getCachedFull(id: String?): ImageBitmap? =
        if (id != null && id == cachedFullId) cachedFullBitmap else null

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
        val wp = findById(id) ?: return null
        if (cachedFullId == wp.id && cachedFullBitmap != null) return cachedFullBitmap
        return withContext(Dispatchers.IO) {
            decodeAssetBitmap(context, wp.assetPath, reqWidth = reqWidth, reqHeight = reqHeight)?.asImageBitmap()?.also {
                cachedFullId = wp.id
                cachedFullBitmap = it
            }
        }
    }

    /**
     * Applies a bundled wallpaper to Android's Lock Screen and/or System Home Screen via [WallpaperManager].
     */
    suspend fun applySystemWallpaper(
        context: Context,
        wallpaperId: String,
        target: WallpaperTarget
    ): Boolean {
        val wp = findById(wallpaperId) ?: return false
        val flags = when (target) {
            WallpaperTarget.HOME_ONLY -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.LOCK_SCREEN -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.HOME_AND_LOCK -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeAssetBitmap(context, wp.assetPath, reqWidth = 1440, reqHeight = 3120)
                    ?: return@runCatching false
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
