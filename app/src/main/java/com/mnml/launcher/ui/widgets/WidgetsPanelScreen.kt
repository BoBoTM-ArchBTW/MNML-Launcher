package com.mnml.launcher.ui.widgets

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.mnml.launcher.data.apps.AppListLogic
import com.mnml.launcher.data.widgets.AvailableWidgetGroup
import com.mnml.launcher.data.widgets.AvailableWidgetItem
import com.mnml.launcher.data.widgets.LauncherWidgetManager
import com.mnml.launcher.data.widgets.PlacedWidget
import com.mnml.launcher.data.widgets.WidgetGridMath
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlin.math.roundToInt

/**
 * Page 0 (swipe right from Home): 4-column, infinitely vertically scrollable Android Widgets space
 * with centered header matching Notes and discreet action buttons placed below all widgets.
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
    onDraggingWidgetChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var isEditMode by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
        // Centered "Widgets" title matching Notes page typography
        Text(
            text = strings.widgetsTitle,
            color = MnmlColors.PureWhite,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 14.dp)
        )

        if (placedWidgets.isEmpty()) {
            // Controls right below the title when there are no widgets yet
            WidgetsActionBar(
                hasWidgets = false,
                isEditMode = false,
                onToggleEdit = {},
                onAddWidget = onOpenWidgetPicker,
                onOpenSettings = onOpenSettings
            )
            Spacer(modifier = Modifier.height(16.dp))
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
                        .background(Color(0x22FFFFFF)),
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
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.emptyWidgetsSubtitle,
                    color = MnmlColors.MutedWhite,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val gridLayout = remember(placedWidgets) { WidgetGridMath.layout(placedWidgets) }
            val scrollState = rememberScrollState()
            val gapDp = 10.dp
            val cellHeightDp = 88.dp

            // Measure exact visible viewport height so any widget that cannot fit completely
            // on the first screen is pushed cleanly below the fold until the user scrolls.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val viewportHeightDp = maxHeight
                val cellWidthDp = (maxWidth - gapDp * (WidgetGridMath.COLUMNS - 1)) / WidgetGridMath.COLUMNS
                val stepXPx = with(density) { (cellWidthDp + gapDp).toPx() }.coerceAtLeast(1f)
                val stepYPx = with(density) { (cellHeightDp + gapDp).toPx() }.coerceAtLeast(1f)

                val (yPositionsDp, foldTotalHeightDp) = remember(gridLayout, viewportHeightDp) {
                    WidgetGridMath.computeFoldAwareYPositions(
                        placements = gridLayout.placements,
                        cellHeightDp = cellHeightDp.value,
                        gapDp = gapDp.value,
                        viewportHeightDp = viewportHeightDp.value
                    )
                }
                val extraEditHeight = if (isEditMode) (cellHeightDp + gapDp) * 2 else 0.dp
                val totalHeightDp = foldTotalHeightDp.dp + extraEditHeight

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(bottom = 44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalHeightDp)
                    ) {
                        gridLayout.placements.forEachIndexed { idx, placement ->
                            key(placement.widget.appWidgetId) {
                                var isResizing by remember { mutableStateOf(false) }
                                var previewCols by remember(placement.colSpan) { mutableIntStateOf(placement.colSpan) }
                                var previewRows by remember(placement.rowSpan) { mutableIntStateOf(placement.rowSpan) }
                                var dragAccumX by remember { mutableFloatStateOf(0f) }
                                var dragAccumY by remember { mutableFloatStateOf(0f) }

                                val activeCols = if (isResizing) previewCols else placement.colSpan
                                val activeRows = if (isResizing) previewRows else placement.rowSpan

                                val wDp = cellWidthDp * activeCols + gapDp * (activeCols - 1)
                                val hDp = cellHeightDp * activeRows + gapDp * (activeRows - 1)
                                val xDp = (cellWidthDp + gapDp) * placement.col
                                val yDp = (yPositionsDp.getOrNull(idx) ?: ((cellHeightDp.value + gapDp.value) * placement.row)).dp

                            Box(
                                modifier = Modifier
                                    .zIndex(if (isResizing) 20f else 1f)
                                    .offset(x = xDp, y = yDp)
                                    .width(wDp)
                                    .height(hDp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .then(
                                        if (isEditMode) {
                                            Modifier.border(
                                                width = if (isResizing) 2.dp else 1.25.dp,
                                                color = if (isResizing) MnmlColors.PureWhite else Color(0x99FFFFFF),
                                                shape = RoundedCornerShape(22.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        widgetManager.createHostView(
                                            appWidgetId = placement.widget.appWidgetId,
                                            widthDp = wDp.value.roundToInt(),
                                            heightDp = hDp.value.roundToInt()
                                        )?.apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        } ?: View(ctx)
                                    },
                                    update = { view ->
                                        if (view is AppWidgetHostView) {
                                            widgetManager.updateWidgetSize(
                                                view,
                                                wDp.value.roundToInt(),
                                                hDp.value.roundToInt()
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Edit mode overlay with native-feeling drag-from-edges handles
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isEditMode,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x88101014))
                                    ) {
                                        // Top-right move & delete controls
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (idx > 0) {
                                                MiniControlChip(onClick = { onMoveWidget(placement.widget.appWidgetId, -1) }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowUpward,
                                                        contentDescription = strings.moveUp,
                                                        tint = MnmlColors.PureWhite,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            if (idx < placedWidgets.lastIndex) {
                                                MiniControlChip(onClick = { onMoveWidget(placement.widget.appWidgetId, 1) }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowDownward,
                                                        contentDescription = strings.moveDown,
                                                        tint = MnmlColors.PureWhite,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            MiniControlChip(
                                                bg = Color(0xDD6E222A),
                                                onClick = { onRemoveWidget(placement.widget.appWidgetId) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = strings.removeWidget,
                                                    tint = MnmlColors.PureWhite,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }

                                        // Live dimension badge while dragging
                                        if (isResizing) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0xE6141418))
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = "${activeCols} × ${activeRows}",
                                                    color = MnmlColors.PureWhite,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }

                                        // RIGHT EDGE drag handle -> resize width (1..4 cols)
                                        Box(
                                            contentAlignment = Alignment.CenterEnd,
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .fillMaxHeight(0.65f)
                                                .width(28.dp)
                                                .pointerInput(placement.widget.appWidgetId, placement.colSpan, placement.rowSpan) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            isResizing = true
                                                            previewCols = placement.colSpan
                                                            previewRows = placement.rowSpan
                                                            dragAccumX = 0f
                                                            onDraggingWidgetChanged(true)
                                                        },
                                                        onDragEnd = {
                                                            isResizing = false
                                                            onDraggingWidgetChanged(false)
                                                            if (previewCols != placement.colSpan) {
                                                                onResizeWidget(placement.widget.appWidgetId, previewCols, placement.rowSpan)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            isResizing = false
                                                            onDraggingWidgetChanged(false)
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragAccumX += dragAmount.x
                                                            val deltaCols = (dragAccumX / stepXPx).roundToInt()
                                                            val maxAllowed = (WidgetGridMath.COLUMNS - placement.col).coerceAtLeast(1)
                                                            val next = (placement.colSpan + deltaCols).coerceIn(1, maxAllowed)
                                                            if (next != previewCols) {
                                                                previewCols = next
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    )
                                                }
                                                .padding(end = 5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(34.dp)
                                                    .clip(CircleShape)
                                                    .background(MnmlColors.PureWhite)
                                            )
                                        }

                                        // BOTTOM EDGE drag handle -> resize height (1..6 rows)
                                        Box(
                                            contentAlignment = Alignment.BottomCenter,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth(0.65f)
                                                .height(28.dp)
                                                .pointerInput(placement.widget.appWidgetId, placement.colSpan, placement.rowSpan) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            isResizing = true
                                                            previewCols = placement.colSpan
                                                            previewRows = placement.rowSpan
                                                            dragAccumY = 0f
                                                            onDraggingWidgetChanged(true)
                                                        },
                                                        onDragEnd = {
                                                            isResizing = false
                                                            onDraggingWidgetChanged(false)
                                                            if (previewRows != placement.rowSpan) {
                                                                onResizeWidget(placement.widget.appWidgetId, placement.colSpan, previewRows)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            isResizing = false
                                                            onDraggingWidgetChanged(false)
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragAccumY += dragAmount.y
                                                            val deltaRows = (dragAccumY / stepYPx).roundToInt()
                                                            val next = (placement.rowSpan + deltaRows).coerceIn(1, 6)
                                                            if (next != previewRows) {
                                                                previewRows = next
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    )
                                                }
                                                .padding(bottom = 5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(34.dp)
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(MnmlColors.PureWhite)
                                            )
                                        }

                                        // BOTTOM-RIGHT CORNER handle -> resize width & height simultaneously!
                                        Box(
                                            contentAlignment = Alignment.BottomEnd,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(32.dp)
                                                .pointerInput(placement.widget.appWidgetId, placement.colSpan, placement.rowSpan) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            isResizing = true
                                                            previewCols = placement.colSpan
                                                            previewRows = placement.rowSpan
                                                            dragAccumX = 0f
                                                            dragAccumY = 0f
                                                            onDraggingWidgetChanged(true)
                                                        },
                                                        onDragEnd = {
                                                            isResizing = false
                                                            onDraggingWidgetChanged(false)
                                                            if (previewCols != placement.colSpan || previewRows != placement.rowSpan) {
                                                                onResizeWidget(placement.widget.appWidgetId, previewCols, previewRows)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            isResizing = false
                                                            onDraggingWidgetChanged(false)
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragAccumX += dragAmount.x
                                                            dragAccumY += dragAmount.y
                                                            val maxAllowed = (WidgetGridMath.COLUMNS - placement.col).coerceAtLeast(1)
                                                            val nextCols = (placement.colSpan + (dragAccumX / stepXPx).roundToInt())
                                                                .coerceIn(1, maxAllowed)
                                                            val nextRows = (placement.rowSpan + (dragAccumY / stepYPx).roundToInt())
                                                                .coerceIn(1, 6)
                                                            if (nextCols != previewCols || nextRows != previewRows) {
                                                                previewCols = nextCols
                                                                previewRows = nextRows
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    )
                                                }
                                                .padding(7.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(CircleShape)
                                                    .background(MnmlColors.PureWhite)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Action controls placed cleanly underneath all placed widgets
                WidgetsActionBar(
                    hasWidgets = true,
                    isEditMode = isEditMode,
                    onToggleEdit = { isEditMode = !isEditMode },
                    onAddWidget = onOpenWidgetPicker,
                    onOpenSettings = onOpenSettings
                )
                }
            }
        }
        }
    }
}

@Composable
private fun WidgetsActionBar(
    hasWidgets: Boolean,
    isEditMode: Boolean,
    onToggleEdit: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasWidgets) {
            WidgetBottomPill(
                bg = if (isEditMode) MnmlColors.PureWhite else MnmlColors.FrostedCardStrong,
                onClick = onToggleEdit
            ) {
                Icon(
                    imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = strings.editWidgets,
                    tint = if (isEditMode) MnmlColors.OnLight else MnmlColors.PureWhite,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isEditMode) strings.done else strings.editWidgets,
                    color = if (isEditMode) MnmlColors.OnLight else MnmlColors.PureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        WidgetBottomPill(onClick = onAddWidget) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = strings.addWidget,
                tint = MnmlColors.PureWhite,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = strings.addWidget,
                color = MnmlColors.PureWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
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

@Composable
private fun WidgetBottomPill(
    onClick: () -> Unit,
    bg: Color = MnmlColors.FrostedCardStrong,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun MiniControlChip(
    onClick: () -> Unit,
    bg: Color = Color(0xDD1C1C20),
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun WidgetPickerScreen(
    groups: List<AvailableWidgetGroup>,
    widgetManager: LauncherWidgetManager,
    onPickWidget: (AppWidgetProviderInfo, Int, Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }

    val filteredGroups = remember(groups, query) {
        val normQuery = AppListLogic.normalize(query)
        if (normQuery.isEmpty()) {
            groups
        } else {
            groups.mapNotNull { group ->
                val appMatches = AppListLogic.normalize(group.appLabel).contains(normQuery)
                if (appMatches) {
                    group
                } else {
                    val matchingWidgets = group.widgets.filter { item ->
                        AppListLogic.normalize(item.label).contains(normQuery) ||
                            (item.description != null && AppListLogic.normalize(item.description).contains(normQuery))
                    }
                    if (matchingWidgets.isEmpty()) null else group.copy(widgets = matchingWidgets)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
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

        // Search widgets by app name or widget name
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1A191F))
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MnmlColors.MutedWhite,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = strings.searchWidgetsHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 14.5.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(MnmlColors.PureWhite),
                    textStyle = TextStyle(color = MnmlColors.PureWhite, fontSize = 14.5.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable { query = "" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (filteredGroups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.noAppsFound,
                    color = MnmlColors.MutedWhite,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(items = filteredGroups, key = { it.packageName }) { group ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1A191F))
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.appLabel,
                                color = MnmlColors.PureWhite,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${group.widgets.size}",
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            group.widgets.forEach { item ->
                                WidgetPickerPreviewCard(
                                    item = item,
                                    widgetManager = widgetManager,
                                    onClick = {
                                        onPickWidget(
                                            item.providerInfo,
                                            item.defaultColSpan,
                                            item.defaultRowSpan
                                        )
                                    }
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

@Composable
private fun WidgetPickerPreviewCard(
    item: AvailableWidgetItem,
    widgetManager: LauncherWidgetManager,
    onClick: () -> Unit
) {
    val preview by produceState(
        initialValue = widgetManager.getCachedPreview(item.providerKey),
        key1 = item.providerKey
    ) {
        if (value == null) {
            value = widgetManager.loadWidgetPreview(item)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF23212A))
            .border(0.5.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    color = MnmlColors.PureWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!item.description.isNullOrBlank()) {
                    Text(
                        text = item.description,
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp,
                        maxLines = 2
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${item.defaultColSpan}×${item.defaultRowSpan}",
                color = MnmlColors.SoftWhite,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x22FFFFFF))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp, max = 148.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF141319))
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview!!,
                    contentDescription = item.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp, max = 128.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = null,
                    tint = MnmlColors.MutedWhite.copy(alpha = 0.55f),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

