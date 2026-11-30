package com.mnml.launcher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.mnml.launcher.data.widgets.AvailableWidgetGroup
import com.mnml.launcher.data.widgets.LauncherWidgetManager
import com.mnml.launcher.data.widgets.PlacedWidget
import com.mnml.launcher.data.widgets.WidgetGridMath
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlin.math.roundToInt

/**
 * Page 0 (swipe right from Home): 4-column, infinitely vertically scrollable Android Widgets space.
 */
@Composable
fun WidgetsPanelScreen(
    placedWidgets: List<PlacedWidget>,
    widgetManager: LauncherWidgetManager,
    onOpenWidgetPicker: () -> Unit,
    onResizeWidget: (appWidgetId: Int, newColSpan: Int, newRowSpan: Int) -> Unit,
    onMoveWidget: (appWidgetId: Int, delta: Int) -> Unit,
    onRemoveWidget: (appWidgetId: Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var isEditMode by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // Minimal top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp, start = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.widgetsTitle,
                color = MnmlColors.PureWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (placedWidgets.isNotEmpty()) {
                    IconButton(
                        onClick = { isEditMode = !isEditMode },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isEditMode) MnmlColors.PureWhite else MnmlColors.FrostedCard)
                    ) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                            contentDescription = strings.editWidgets,
                            tint = if (isEditMode) Color(0xFF141418) else MnmlColors.PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenWidgetPicker,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MnmlColors.FrostedCard)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.addWidget,
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MnmlColors.FrostedCard)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = strings.settingsTitle,
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (placedWidgets.isEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MnmlColors.FrostedCardStrong)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenWidgetPicker)
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x26FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = strings.emptyWidgetsTitle,
                    color = MnmlColors.PureWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.emptyWidgetsSubtitle,
                    color = MnmlColors.MutedWhite,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MnmlColors.PureWhite)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color(0xFF141418),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.addWidget,
                        color = Color(0xFF141418),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            val gridLayout = remember(placedWidgets) { WidgetGridMath.layout(placedWidgets) }
            val scrollState = rememberScrollState()
            val gapDp = 10.dp
            val cellHeightDp = 88.dp

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 48.dp)
            ) {
                val cellWidthDp = (maxWidth - gapDp * (WidgetGridMath.COLUMNS - 1)) / WidgetGridMath.COLUMNS
                val totalHeightDp = cellHeightDp * gridLayout.totalRows +
                    gapDp * (gridLayout.totalRows - 1).coerceAtLeast(0)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalHeightDp)
                ) {
                    gridLayout.placements.forEachIndexed { idx, placement ->
                        key(placement.widget.appWidgetId) {
                            val wDp = cellWidthDp * placement.colSpan + gapDp * (placement.colSpan - 1)
                            val hDp = cellHeightDp * placement.rowSpan + gapDp * (placement.rowSpan - 1)
                            val xDp = (cellWidthDp + gapDp) * placement.col
                            val yDp = (cellHeightDp + gapDp) * placement.row

                            Box(
                                modifier = Modifier
                                    .offset(x = xDp, y = yDp)
                                    .width(wDp)
                                    .height(hDp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .then(
                                        if (isEditMode) {
                                            Modifier.border(
                                                1.25.dp,
                                                Color(0x99FFFFFF),
                                                RoundedCornerShape(22.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                AndroidView(
                                    factory = {
                                        widgetManager.createHostView(
                                            appWidgetId = placement.widget.appWidgetId,
                                            widthDp = wDp.value.roundToInt(),
                                            heightDp = hDp.value.roundToInt()
                                        )?.apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        } ?: android.view.View(it)
                                    },
                                    update = { view ->
                                        if (view is android.appwidget.AppWidgetHostView) {
                                            widgetManager.updateWidgetSize(
                                                view,
                                                wDp.value.roundToInt(),
                                                hDp.value.roundToInt()
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Edit overlay controls: resize 1..4 cols x 1..6 rows, reorder, delete
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isEditMode,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xB8101014))
                                            .padding(8.dp)
                                    ) {
                                        // Top row: move & delete
                                        Row(
                                            modifier = Modifier.align(Alignment.TopEnd),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (idx > 0) {
                                                MiniControlChip(onClick = { onMoveWidget(placement.widget.appWidgetId, -1) }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowUpward,
                                                        contentDescription = strings.moveUp,
                                                        tint = MnmlColors.PureWhite,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            if (idx < placedWidgets.lastIndex) {
                                                MiniControlChip(onClick = { onMoveWidget(placement.widget.appWidgetId, 1) }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowDownward,
                                                        contentDescription = strings.moveDown,
                                                        tint = MnmlColors.PureWhite,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            MiniControlChip(
                                                bg = Color(0xCC5A1E24),
                                                onClick = { onRemoveWidget(placement.widget.appWidgetId) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = strings.removeWidget,
                                                    tint = MnmlColors.PureWhite,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }

                                        // Bottom row: Width (1..4) & Height (1..6) cycle chips
                                        Row(
                                            modifier = Modifier.align(Alignment.BottomStart),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            MiniControlChip(
                                                onClick = {
                                                    val nextCols = if (placement.colSpan >= WidgetGridMath.COLUMNS) 1 else placement.colSpan + 1
                                                    onResizeWidget(placement.widget.appWidgetId, nextCols, placement.rowSpan)
                                                }
                                            ) {
                                                Text(
                                                    text = "${strings.widgetWidthLabel}:${placement.colSpan}/4",
                                                    color = MnmlColors.PureWhite,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            MiniControlChip(
                                                onClick = {
                                                    val nextRows = if (placement.rowSpan >= 6) 1 else placement.rowSpan + 1
                                                    onResizeWidget(placement.widget.appWidgetId, placement.colSpan, nextRows)
                                                }
                                            ) {
                                                Text(
                                                    text = "${strings.widgetHeightLabel}:${placement.rowSpan}",
                                                    color = MnmlColors.PureWhite,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniControlChip(
    onClick: () -> Unit,
    bg: Color = Color(0xCC282630),
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun WidgetPickerScreen(
    groups: List<AvailableWidgetGroup>,
    onPickWidget: (AppWidgetProviderInfo, Int, Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFA0E0E13))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.pickWidgetTitle,
                color = MnmlColors.PureWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.done,
                    tint = MnmlColors.PureWhite
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(items = groups, key = { it.packageName }) { group ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1A191F))
                        .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = group.appLabel,
                        color = MnmlColors.PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    group.widgets.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF23212A))
                                .clickable {
                                    onPickWidget(item.providerInfo, item.defaultColSpan, item.defaultRowSpan)
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.label,
                                color = MnmlColors.SoftWhite,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${item.defaultColSpan}×${item.defaultRowSpan}",
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x22FFFFFF))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}
