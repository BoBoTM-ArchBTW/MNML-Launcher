package com.mnml.launcher.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mnml.launcher.data.pages.LauncherPage
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

fun launcherPageIconFor(page: LauncherPage): ImageVector = when (page) {
    LauncherPage.WIDGETS -> Icons.Rounded.Widgets
    LauncherPage.HOME -> Icons.Rounded.Home
    LauncherPage.NOTES -> Icons.Rounded.EditNote
    LauncherPage.CALCULATOR -> Icons.Rounded.Calculate
    LauncherPage.GAMES -> Icons.Rounded.SportsEsports
    LauncherPage.TIMER -> Icons.Rounded.Timer
    LauncherPage.HABITS -> Icons.Rounded.CheckCircleOutline
    LauncherPage.CONVERTER -> Icons.Rounded.Straighten
    LauncherPage.COMPASS -> Icons.Rounded.Explore
}

/**
 * Settings screen to enable/disable launcher pages, reorder them via drag-and-drop
 * (including positioning Home anywhere in the sequence), and toggle infinite page looping.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PagesPickerScreen(
    enabledPages: List<LauncherPage>,
    pagesLoopEnabled: Boolean,
    onTogglePage: (LauncherPage) -> Unit,
    onCommitOrder: (List<LauncherPage>) -> Unit,
    onLoopChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isCz = strings.isCzech
    val haptic = LocalHapticFeedback.current

    var localEnabled by remember(enabledPages) { mutableStateOf(enabledPages) }
    var draggingPage by remember { mutableStateOf<LauncherPage?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(160f) }

    val latestCommit by rememberUpdatedState(onCommitOrder)
    val latestEnabled by rememberUpdatedState(localEnabled)

    val disabledPages = remember(localEnabled) {
        LauncherPage.entries.filter { it !in localEnabled }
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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCz) "Stránky launcheru" else "Launcher Pages",
                    color = MnmlColors.PureWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isCz) {
                        "Zapni stránky a přetažením za = nastav pořadí zleva doprava"
                    } else {
                        "Toggle pages & drag = to arrange left-to-right order"
                    },
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.5.sp
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.done,
                    tint = MnmlColors.SoftWhite
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Loop mode card
            item(key = "pages_loop_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MnmlColors.CardSurface)
                        .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLoopChange(!pagesLoopEnabled)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (pagesLoopEnabled) MnmlColors.PureWhite else MnmlColors.ElevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AllInclusive,
                            contentDescription = null,
                            tint = if (pagesLoopEnabled) MnmlColors.OnLight else MnmlColors.SoftWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCz) "Nekonečné posouvání (Loop)" else "Infinite Loop",
                            color = MnmlColors.PureWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (isCz) {
                                "Posun z poslední stránky plynule přejde na první"
                            } else {
                                "Swiping past the last page wraps around to the first"
                            },
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = pagesLoopEnabled,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLoopChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MnmlColors.OnLight,
                            checkedTrackColor = MnmlColors.PureWhite,
                            uncheckedThumbColor = MnmlColors.MutedWhite,
                            uncheckedTrackColor = MnmlColors.ElevatedSurface
                        )
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Active pages section
            item(key = "pages_active_label") {
                Text(
                    text = if (isCz) "AKTIVNÍ STRÁNKY (ZLEVA DOPRAVA)" else "ACTIVE PAGES (LEFT TO RIGHT)",
                    color = MnmlColors.MutedWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            items(items = localEnabled, key = { "page_on_${it.id}" }) { page ->
                val isDragging = draggingPage == page
                val isHome = page.isAlwaysEnabled

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else 0f)
                        .onSizeChanged { if (it.height > 0) rowHeightPx = it.height.toFloat() }
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDragging) MnmlColors.ElevatedSurface else MnmlColors.CardSurface)
                        .border(
                            if (isHome) 1.dp else 0.75.dp,
                            if (isHome) Color(0x50FFFFFF) else MnmlColors.SubtleBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .then(if (isDragging) Modifier else Modifier.animateItem())
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MnmlColors.PureWhite),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = launcherPageIconFor(page),
                            contentDescription = null,
                            tint = MnmlColors.OnLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = page.label(isCz),
                            color = MnmlColors.PureWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = page.hint(isCz),
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.5.sp
                        )
                    }
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .pointerInput(page.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingPage = page
                                        dragOffsetY = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        draggingPage = null
                                        dragOffsetY = 0f
                                        latestCommit(latestEnabled)
                                    },
                                    onDragCancel = {
                                        draggingPage = null
                                        dragOffsetY = 0f
                                        latestCommit(latestEnabled)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val step = rowHeightPx.coerceAtLeast(100f)
                                        val threshold = step * 0.55f
                                        val mutable = latestEnabled.toMutableList()
                                        var curIdx = mutable.indexOf(page)
                                        if (curIdx == -1) return@detectDragGestures
                                        var moved = false
                                        while (dragOffsetY > threshold && curIdx < mutable.lastIndex) {
                                            val item = mutable.removeAt(curIdx)
                                            curIdx += 1
                                            mutable.add(curIdx, item)
                                            dragOffsetY -= step
                                            moved = true
                                        }
                                        while (dragOffsetY < -threshold && curIdx > 0) {
                                            val item = mutable.removeAt(curIdx)
                                            curIdx -= 1
                                            mutable.add(curIdx, item)
                                            dragOffsetY += step
                                            moved = true
                                        }
                                        if (moved) {
                                            localEnabled = mutable.toList()
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = null,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (isHome) {
                        Box(
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x22FFFFFF))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isCz) "HLAVNÍ" else "MAIN",
                                color = MnmlColors.SoftWhite,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                localEnabled = localEnabled.filterNot { it == page }
                                onTogglePage(page)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isCz) "Vypnout" else "Disable",
                                tint = MnmlColors.MutedWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (disabledPages.isNotEmpty()) {
                item(key = "pages_avail_label") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isCz) "DALŠÍ DOSTUPNÉ STRÁNKY" else "AVAILABLE PAGES",
                        color = MnmlColors.MutedWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }

                items(items = disabledPages, key = { "page_off_${it.id}" }) { page ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MnmlColors.CardSurface.copy(alpha = 0.72f))
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                localEnabled = localEnabled + page
                                onTogglePage(page)
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MnmlColors.ElevatedSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = launcherPageIconFor(page),
                                contentDescription = null,
                                tint = MnmlColors.SoftWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = page.label(isCz),
                                color = MnmlColors.SoftWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = page.hint(isCz),
                                color = MnmlColors.MutedWhite,
                                fontSize = 11.5.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (isCz) "Přidat" else "Enable",
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            item(key = "pages_bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        }
    }
}
