package com.mnml.launcher.data.widgets

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class PlacedWidget(
    val appWidgetId: Int,
    val colSpan: Int = 4,
    val rowSpan: Int = 2
) {
    val clampedColSpan: Int get() = colSpan.coerceIn(1, WidgetGridMath.COLUMNS)
    val clampedRowSpan: Int get() = rowSpan.coerceIn(1, 6)
}

@Immutable
data class GridWidgetPlacement(
    val widget: PlacedWidget,
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int
)

@Immutable
data class WidgetGridLayout(
    val placements: List<GridWidgetPlacement>,
    val totalRows: Int
)

/**
 * Pure 4-column, infinitely vertically growing bin-packing layout for Android widgets.
 */
object WidgetGridMath {
    const val COLUMNS = 4

    fun layout(widgets: List<PlacedWidget>): WidgetGridLayout {
        if (widgets.isEmpty()) return WidgetGridLayout(emptyList(), 0)

        val occupied = mutableListOf<BooleanArray>()
        fun ensureRows(needed: Int) {
            while (occupied.size < needed) {
                occupied.add(BooleanArray(COLUMNS))
            }
        }

        val placements = ArrayList<GridWidgetPlacement>(widgets.size)
        var maxRowUsed = 0

        for (w in widgets) {
            val cSpan = w.clampedColSpan
            val rSpan = w.clampedRowSpan
            var placed = false
            var row = 0

            while (!placed) {
                ensureRows(row + rSpan)
                for (col in 0..(COLUMNS - cSpan)) {
                    var fits = true
                    for (r in row until row + rSpan) {
                        for (c in col until col + cSpan) {
                            if (occupied[r][c]) {
                                fits = false
                                break
                            }
                        }
                        if (!fits) break
                    }
                    if (fits) {
                        for (r in row until row + rSpan) {
                            for (c in col until col + cSpan) {
                                occupied[r][c] = true
                            }
                        }
                        placements.add(
                            GridWidgetPlacement(
                                widget = w,
                                col = col,
                                row = row,
                                colSpan = cSpan,
                                rowSpan = rSpan
                            )
                        )
                        if (row + rSpan > maxRowUsed) {
                            maxRowUsed = row + rSpan
                        }
                        placed = true
                        break
                    }
                }
                if (!placed) row++
            }
        }

        return WidgetGridLayout(placements = placements, totalRows = maxRowUsed)
    }
}

object WidgetCodec {
    fun encode(widgets: List<PlacedWidget>): String {
        val arr = JSONArray()
        widgets.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("id", w.appWidgetId)
                    put("cols", w.clampedColSpan)
                    put("rows", w.clampedRowSpan)
                }
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<PlacedWidget> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    if (id < 0) continue
                    add(
                        PlacedWidget(
                            appWidgetId = id,
                            colSpan = obj.optInt("cols", 4).coerceIn(1, WidgetGridMath.COLUMNS),
                            rowSpan = obj.optInt("rows", 2).coerceIn(1, 6)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
