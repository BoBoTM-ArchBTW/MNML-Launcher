package com.mnml.launcher.data.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.mnml.launcher.data.apps.AppInfo
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Discovers installed third-party Android icon packs, parses their `appfilter.xml`,
 * and renders themed icons or Nothing-style automatic monochrome B&W icons.
 */
class IconPackManager(private val context: Context) {

    companion object {
        private val ICON_PACK_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "org.adw.launcher.icons.ACTION_PICK_ICON",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.fede.launcher.THEME_ICONPACK",
            "com.nothing.launcher.THEME",
            "net.oneplus.launcher.icons.ACTION_PICK_ICON"
        )

        private const val MONOCHROME_BG_COLOR = 0xFF1A1A1F.toInt()
        private const val MONOCHROME_FG_COLOR = 0xFFF3F3F6.toInt()
    }

    @Volatile
    private var loadedPackPackage: String? = null

    @Volatile
    private var loadedPackResources: Resources? = null

    @Volatile
    private var loadedAppFilter: AppFilterData? = null

    fun discoverInstalledIconPacks(): List<InstalledIconPack> {
        val pm = context.packageManager
        val discovered = LinkedHashMap<String, InstalledIconPack>()

        for (action in ICON_PACK_ACTIONS) {
            val intent = Intent(action)
            val resolved = runCatching {
                pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())

            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || pkg in discovered) continue
                val appLabel = runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrElse { ri.loadLabel(pm).toString() }

                discovered[pkg] = InstalledIconPack(
                    packageName = pkg,
                    label = appLabel.ifBlank { pkg }
                )
            }
        }

        return discovered.values.sortedBy { it.label.lowercase() }
    }

    fun renderIcon(
        app: AppInfo,
        systemDrawable: Drawable,
        iconStyle: IconStyle,
        autoMonochromeUnthemed: Boolean,
        sizePx: Int = 144
    ): Bitmap {
        return when (iconStyle) {
            IconStyle.System -> drawableToBitmap(systemDrawable, sizePx)

            IconStyle.Monochrome -> renderNothingMonochrome(systemDrawable, sizePx)

            is IconStyle.IconPack -> {
                ensurePackLoaded(iconStyle.packageName)
                val packRes = loadedPackResources
                val filter = loadedAppFilter

                if (packRes != null && filter != null) {
                    val drawableName = filter.componentToDrawable[app.key]
                        ?: filter.packageToDrawable[app.packageName]

                    if (drawableName != null) {
                        loadPackDrawable(packRes, iconStyle.packageName, drawableName)?.let { themed ->
                            return drawableToBitmap(themed, sizePx)
                        }
                    }

                    // Unthemed app inside an icon pack:
                    // Prefer automatic monochrome if user enabled it, else apply icon pack mask if available.
                    if (autoMonochromeUnthemed) {
                        return renderNothingMonochrome(systemDrawable, sizePx)
                    }

                    if (filter.iconBacks.isNotEmpty() || filter.iconMask != null || filter.iconUpon != null) {
                        return renderMaskedFallback(
                            systemDrawable = systemDrawable,
                            packRes = packRes,
                            packPackage = iconStyle.packageName,
                            filter = filter,
                            seedKey = app.key,
                            sizePx = sizePx
                        )
                    }
                }

                if (autoMonochromeUnthemed) {
                    renderNothingMonochrome(systemDrawable, sizePx)
                } else {
                    drawableToBitmap(systemDrawable, sizePx)
                }
            }
        }
    }

    @Synchronized
    private fun ensurePackLoaded(packageName: String) {
        if (loadedPackPackage == packageName && loadedAppFilter != null) return
        loadedPackPackage = packageName
        loadedPackResources = null
        loadedAppFilter = null

        val res = runCatching {
            context.packageManager.getResourcesForApplication(packageName)
        }.getOrNull() ?: return

        loadedPackResources = res
        loadedAppFilter = loadAppFilter(res, packageName)
    }

    private fun loadAppFilter(res: Resources, packageName: String): AppFilterData {
        // 1. Try res/xml/appfilter.xml
        val xmlResId = res.getIdentifier("appfilter", "xml", packageName)
        if (xmlResId != 0) {
            runCatching {
                res.getXml(xmlResId).use { parser ->
                    return AppFilterParser.parse(parser)
                }
            }
        }
        // 2. Fallback: assets/appfilter.xml
        runCatching {
            res.assets.open("appfilter.xml").use { stream ->
                return AppFilterParser.parseStream(stream)
            }
        }
        return AppFilterData()
    }

    private fun loadPackDrawable(
        res: Resources,
        packageName: String,
        drawableName: String
    ): Drawable? {
        val resId = res.getIdentifier(drawableName, "drawable", packageName)
        if (resId == 0) return null
        return runCatching { res.getDrawable(resId, null) }.getOrNull()
    }

    /**
     * Renders a crisp Nothing-style monochrome icon with automatic visual bounding-box normalization:
     * - On API 33+, renders the app's native [AdaptiveIconDrawable.getMonochrome] at 2× resolution,
     *   detects the tight visible glyph bounds (eliminating double-insets like Google Drive), and
     *   scales the glyph uniformly to ~54% of the circular icon diameter.
     * - For apps without a native monochrome layer, converts the foreground/icon to high-contrast
     *   monochrome and applies the same optical bounding-box normalization so no icon looks tiny.
     */
    private fun renderNothingMonochrome(drawable: Drawable, sizePx: Int): Bitmap {
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(MONOCHROME_BG_COLOR)

        val oversampleSize = (sizePx * 2).coerceIn(192, 320)

        // 1. Native Android 13+ themed monochrome layer (pixel-perfect vector glyph!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            val mono = drawable.monochrome?.constantState?.newDrawable()?.mutate() ?: drawable.monochrome
            if (mono != null) {
                val rawBmp = Bitmap.createBitmap(oversampleSize, oversampleSize, Bitmap.Config.ARGB_8888)
                val rawCanvas = Canvas(rawBmp)
                mono.colorFilter = PorterDuffColorFilter(MONOCHROME_FG_COLOR, PorterDuff.Mode.SRC_IN)
                mono.setBounds(0, 0, oversampleSize, oversampleSize)
                mono.draw(rawCanvas)

                val bounds = findVisibleAlphaBounds(rawBmp)
                if (bounds != null) {
                    val dest = IconBoundsMath.computeNormalizedDestRect(
                        srcWidth = bounds.width(),
                        srcHeight = bounds.height(),
                        targetCanvasSize = sizePx,
                        targetRatio = 0.54f
                    )
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(rawBmp, bounds, dest, paint)
                    rawBmp.recycle()
                    return output
                }
                rawBmp.recycle()
            }
        }

        // 2. Automatic B&W conversion for apps without native monochrome support
        val rawBmp = Bitmap.createBitmap(oversampleSize, oversampleSize, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(rawBmp)
        val sourceDrawable = if (drawable is AdaptiveIconDrawable && drawable.foreground != null) {
            drawable.foreground
        } else {
            drawable
        }
        sourceDrawable.setBounds(0, 0, oversampleSize, oversampleSize)
        sourceDrawable.draw(rawCanvas)

        val bounds = findVisibleAlphaBounds(rawBmp)
        val srcRect = bounds ?: Rect(0, 0, oversampleSize, oversampleSize)
        val fillFraction = maxOf(srcRect.width(), srcRect.height()).toFloat() / oversampleSize.toFloat()
        // Full-bleed square/circle logos sit comfortably at 0.64; sparse glyphs normalize to 0.56
        val targetRatio = if (fillFraction > 0.85f) 0.64f else 0.56f
        val destRect = IconBoundsMath.computeNormalizedDestRect(
            srcWidth = srcRect.width(),
            srcHeight = srcRect.height(),
            targetCanvasSize = sizePx,
            targetRatio = targetRatio
        )

        // Desaturate + subtle contrast & brightness lift so dark logos remain legible on #1A1A1F
        val grayscale = ColorMatrix().apply { setSaturation(0f) }
        val contrastLift = ColorMatrix(
            floatArrayOf(
                1.25f, 0f, 0f, 0f, 22f,
                0f, 1.25f, 0f, 0f, 22f,
                0f, 0f, 1.25f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        grayscale.postConcat(contrastLift)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(grayscale)
        }
        canvas.drawBitmap(rawBmp, srcRect, destRect, paint)
        rawBmp.recycle()
        return output
    }

    private fun findVisibleAlphaBounds(bitmap: Bitmap, alphaThreshold: Int = 24): Rect? {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha >= alphaThreshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    private fun renderMaskedFallback(
        systemDrawable: Drawable,
        packRes: Resources,
        packPackage: String,
        filter: AppFilterData,
        seedKey: String,
        sizePx: Int
    ): Bitmap {
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val fullRect = Rect(0, 0, sizePx, sizePx)

        // Draw iconback if provided
        if (filter.iconBacks.isNotEmpty()) {
            val chosen = filter.iconBacks[abs(seedKey.hashCode()) % filter.iconBacks.size]
            loadPackDrawable(packRes, packPackage, chosen)?.let { back ->
                back.bounds = fullRect
                back.draw(canvas)
            }
        }

        // Scale and draw original icon
        val iconBmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val iconCanvas = Canvas(iconBmp)
        val scaled = (sizePx * filter.scale).roundToInt().coerceIn(sizePx / 3, sizePx)
        val pad = (sizePx - scaled) / 2
        val raw = drawableToBitmap(systemDrawable, scaled)
        iconCanvas.drawBitmap(raw, null, Rect(pad, pad, pad + scaled, pad + scaled), Paint(Paint.FILTER_BITMAP_FLAG))

        // Apply iconmask if provided
        filter.iconMask?.let { maskName ->
            loadPackDrawable(packRes, packPackage, maskName)?.let { maskDrawable ->
                val maskBmp = drawableToBitmap(maskDrawable, sizePx)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                }
                iconCanvas.drawBitmap(maskBmp, 0f, 0f, maskPaint)
            }
        }

        canvas.drawBitmap(iconBmp, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))

        // Draw iconupon overlay if provided
        filter.iconUpon?.let { uponName ->
            loadPackDrawable(packRes, packPackage, uponName)?.let { upon ->
                upon.bounds = fullRect
                upon.draw(canvas)
            }
        }

        return output
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null &&
            drawable.bitmap.width <= targetSize * 2 && drawable.bitmap.height <= targetSize * 2
        ) {
            return drawable.bitmap
        }
        val size = targetSize.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
