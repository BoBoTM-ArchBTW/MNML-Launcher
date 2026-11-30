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

    @Test
    fun foldAwarePositionsPushPartiallyClippedRowBelowViewport() {
        // 3 full-width rows of height 2 (each 2*88 + 10 = 186dp; gap = 10dp -> step 196dp)
        // Row 0: y=0..186, Row 2: y=196..382, Row 4: y=392..578
        // With viewportHeightDp = 420, Row 4 would peek 28dp at the bottom -> must be pushed to >= 430dp!
        val widgets = listOf(
            PlacedWidget(appWidgetId = 1, colSpan = 4, rowSpan = 2),
            PlacedWidget(appWidgetId = 2, colSpan = 4, rowSpan = 2),
            PlacedWidget(appWidgetId = 3, colSpan = 4, rowSpan = 2)
        )
        val layout = WidgetGridMath.layout(widgets)
        val (yPositions, totalHeight) = WidgetGridMath.computeFoldAwareYPositions(
            placements = layout.placements,
            cellHeightDp = 88f,
            gapDp = 10f,
            viewportHeightDp = 420f
        )

        assertEquals(0f, yPositions[0], 0.01f)
        assertEquals(196f, yPositions[1], 0.01f)
        assertEquals(430f, yPositions[2], 0.01f)
        assertEquals(430f + 186f, totalHeight, 0.01f)
    }
}
