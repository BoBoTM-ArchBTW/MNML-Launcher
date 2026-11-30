package com.mnml.launcher.data.icons

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.io.StringReader

/**
 * Parses standard Android launcher icon pack `appfilter.xml` files.
 * Pure Kotlin/XmlPullParser logic so it can be unit-tested on JVM and used with both
 * `Resources.getXml()` and `AssetManager.open("appfilter.xml")`.
 */
object AppFilterParser {

    fun parseXmlText(xml: String): AppFilterData {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))
        return parse(parser)
    }

    fun parseStream(input: InputStream): AppFilterData {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")
        return parse(parser)
    }

    fun parse(parser: XmlPullParser): AppFilterData {
        val componentMap = HashMap<String, String>(512)
        val packageMap = HashMap<String, String>(512)
        val iconBacks = mutableListOf<String>()
        var iconMask: String? = null
        var iconUpon: String? = null
        var scale = 1.0f

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name?.lowercase()) {
                    "item" -> {
                        val componentRaw = parser.getAttributeValue(null, "component")
                        val drawable = parser.getAttributeValue(null, "drawable")
                        if (!componentRaw.isNullOrBlank() && !drawable.isNullOrBlank()) {
                            parseComponentInfo(componentRaw)?.let { (pkg, cls) ->
                                val key = "$pkg/$cls"
                                componentMap[key] = drawable
                                if (pkg !in packageMap) {
                                    packageMap[pkg] = drawable
                                }
                            }
                        }
                    }

                    "iconback" -> {
                        for (i in 0 until parser.attributeCount) {
                            val attrName = parser.getAttributeName(i)
                            if (attrName.startsWith("img")) {
                                parser.getAttributeValue(i)?.takeIf { it.isNotBlank() }?.let {
                                    iconBacks.add(it)
                                }
                            }
                        }
                    }

                    "iconmask" -> {
                        iconMask = parser.getAttributeValue(null, "img1")?.takeIf { it.isNotBlank() }
                    }

                    "iconupon" -> {
                        iconUpon = parser.getAttributeValue(null, "img1")?.takeIf { it.isNotBlank() }
                    }

                    "scale" -> {
                        parser.getAttributeValue(null, "factor")?.toFloatOrNull()?.let {
                            if (it in 0.2f..1.5f) scale = it
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return AppFilterData(
            componentToDrawable = componentMap,
            packageToDrawable = packageMap,
            iconBacks = iconBacks,
            iconMask = iconMask,
            iconUpon = iconUpon,
            scale = scale
        )
    }

    /**
     * Parses `ComponentInfo{com.example/com.example.MainActivity}` or `ComponentInfo{com.example/.MainActivity}`
     * into normalized `(packageName, fullClassName)`.
     */
    internal fun parseComponentInfo(raw: String): Pair<String, String>? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        val inner = if (start >= 0 && end > start) raw.substring(start + 1, end) else raw
        val slash = inner.indexOf('/')
        if (slash <= 0 || slash >= inner.lastIndex) return null
        val pkg = inner.substring(0, slash).trim()
        val rawCls = inner.substring(slash + 1).trim()
        val fullCls = if (rawCls.startsWith(".")) "$pkg$rawCls" else rawCls
        return pkg to fullCls
    }
}
