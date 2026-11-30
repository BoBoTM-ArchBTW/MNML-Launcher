package com.mnml.launcher

import com.mnml.launcher.data.icons.AppFilterParser
import com.mnml.launcher.data.icons.IconStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class IconPackParserTest {

    @Test
    fun parseAppFilterExtractsComponentsFallbackAndMasks() {
        val sampleXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <iconback img1="icon_back_1" img2="icon_back_2" />
                <iconmask img1="icon_mask" />
                <iconupon img1="icon_upon" />
                <scale factor="0.82" />
                <item component="ComponentInfo{com.opera.browser/com.opera.Opera}" drawable="ic_opera" />
                <item component="ComponentInfo{com.google.android.youtube/.HomeActivity}" drawable="ic_youtube" />
            </resources>
        """.trimIndent()

        val data = AppFilterParser.parseXmlText(sampleXml)
        assertEquals("ic_opera", data.componentToDrawable["com.opera.browser/com.opera.Opera"])
        assertEquals(
            "ic_youtube",
            data.componentToDrawable["com.google.android.youtube/com.google.android.youtube.HomeActivity"]
        )
        assertEquals("ic_youtube", data.packageToDrawable["com.google.android.youtube"])
        assertEquals(listOf("icon_back_1", "icon_back_2"), data.iconBacks)
        assertEquals("icon_mask", data.iconMask)
        assertEquals("icon_upon", data.iconUpon)
        assertEquals(0.82f, data.scale, 0.001f)
    }

    @Test
    fun iconStyleRoundTripsCleanly() {
        assertEquals(IconStyle.System, IconStyle.deserialize(IconStyle.System.serialize()))
        assertEquals(IconStyle.Monochrome, IconStyle.deserialize(IconStyle.Monochrome.serialize()))
        val pack = IconStyle.IconPack("com.example.nothingicons")
        assertEquals(pack, IconStyle.deserialize(pack.serialize()))
        assertEquals(IconStyle.Monochrome, IconStyle.deserialize(null))
    }
}
