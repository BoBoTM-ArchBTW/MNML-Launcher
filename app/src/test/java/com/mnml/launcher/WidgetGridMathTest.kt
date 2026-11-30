package com.mnml.launcher

import com.mnml.launcher.data.widgets.PlacedWidget
import com.mnml.launcher.data.widgets.WidgetCodec
import com.mnml.launcher.data.widgets.WidgetGridMath
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetGridMathTest {

    @Test
    fun fourColumnGridPacksWidgetsWithoutOverlapAndGrowsDownward() {
        val widgets = listOf(
            PlacedWidget(appWidgetId = 1, colSpan = 2, rowSpan = 2), // (col=0, row=0)
            PlacedWidget(appWidgetId = 2, colSpan = 2, rowSpan = 1), // (col=2, row=0)
            PlacedWidget(appWidgetId = 3, colSpan = 2, rowSpan = 1), // (col=2, row=1)
            PlacedWidget(appWidgetId = 4, colSpan = 4, rowSpan = 3)  // (col=0, row=2)
        )

        val layout = WidgetGridMath.layout(widgets)
        assertEquals(5, layout.totalRows)

        assertEquals(0, layout.placements[0].col)
        assertEquals(0, layout.placements[0].row)

        assertEquals(2, layout.placements[1].col)
        assertEquals(0, layout.placements[1].row)

        assertEquals(2, layout.placements[2].col)
        assertEquals(1, layout.placements[2].row)

        assertEquals(0, layout.placements[3].col)
        assertEquals(2, layout.placements[3].row)
    }

    @Test
    fun widgetCodecRoundTripsCleanly() {
        val widgets = listOf(
            PlacedWidget(appWidgetId = 11, colSpan = 4, rowSpan = 2),
            PlacedWidget(appWidgetId = 22, colSpan = 2, rowSpan = 2)
        )
        val encoded = WidgetCodec.encode(widgets)
        assertEquals(widgets, WidgetCodec.decode(encoded))
    }
}
