package com.mnml.launcher.ui.search

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.search.InAppSearchCatalog
import com.mnml.launcher.data.search.SearchTarget
import com.mnml.launcher.ui.home.AppRowItem
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlin.math.abs

/**
 * Fullscreen Search overlay with:
 * - Swipe down to dismiss smoothly back to Home
 * - Auto-launch when typing narrows down to a single matching app
 * - "Search with" in-app search card (YouTube, YT Music, Google, Maps, Play Store, Drive, Gmail, Opera…)
 *   whenever no local app matches the query
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchOverlay(
    query: String,
    allApps: List<AppInfo>,
    results: List<AppInfo>,
    hiddenKeys: Set<String>,
    iconCacheKey: String,
    circularIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onInAppSearch: (SearchTarget, String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 56.dp.toPx() }

    val inAppTargets = remember(allApps) { InAppSearchCatalog.resolveInstalledTargets(allApps) }
    var prevQueryLen by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Auto-launch when typing forward narrows down to exactly 1 matching app
    LaunchedEffect(query, results) {
        val currentLen = query.trim().length
        if (currentLen > 0 && currentLen > prevQueryLen && results.size == 1) {
            onAppClick(results.first())
        }
        prevQueryLen = currentLen
    }

    // Swipe down at top of search list smoothly dismisses search back to Home
    val swipeDownToDismiss = remember(dismissThresholdPx, onClose) {
        object : NestedScrollConnection {
            private var overscrollDown = 0f
            private var dismissed = false

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f && abs(available.y) > abs(available.x)) {
                    overscrollDown += available.y
                    if (!dismissed && overscrollDown > dismissThresholdPx) {
                        dismissed = true
                        onClose()
                    }
                } else if (available.y < 0f) {
                    overscrollDown = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!dismissed && available.y > 850f && abs(available.y) > abs(available.x)) {
                    dismissed = true
                    onClose()
                }
                overscrollDown = 0f
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E13))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .pointerInput(dismissThresholdPx) {
                var dragY = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragY = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) {
                            dragY += dragAmount
                            if (!triggered && dragY > dismissThresholdPx) {
                                triggered = true
                                onClose()
                            }
                        }
                    }
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1A1920))
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MnmlColors.MutedWhite,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = strings.searchAppsHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 16.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(MnmlColors.PureWhite),
                    textStyle = TextStyle(
                        color = MnmlColors.PureWhite,
                        fontSize = 16.sp
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val topApp = results.firstOrNull()
                            if (topApp != null) {
                                onAppClick(topApp)
                            } else if (query.isNotBlank()) {
                                inAppTargets.firstOrNull()?.let { onInAppSearch(it, query) }
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }

            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = strings.settingsTitle,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.dismiss,
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (results.isEmpty() && query.isNotBlank()) {
            // "Search with" card matching Screenshot_20261130-184721.png
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(swipeDownToDismiss),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item(key = "search_with_header") {
                    Text(
                        text = strings.searchWithTitle,
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
                    )
                }

                item(key = "search_with_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF1A1920))
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(22.dp))
                            .padding(vertical = 8.dp, horizontal = 10.dp)
                    ) {
                        inAppTargets.forEach { target ->
                            InAppSearchTargetRow(
                                target = target,
                                iconCacheKey = iconCacheKey,
                                circularIcons = circularIcons,
                                cachedIcon = target.appInfo?.let { getCachedIcon(it.key) },
                                loadIcon = loadIcon,
                                onClick = { onInAppSearch(target, query) }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(swipeDownToDismiss),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(items = results, key = { it.key }) { app ->
                    AppRowItem(
                        app = app,
                        iconCacheKey = iconCacheKey,
                        circularIcons = circularIcons,
                        cachedIcon = getCachedIcon(app.key),
                        loadIcon = loadIcon,
                        onClick = { onAppClick(app) },
                        onLongClick = { onAppLongClick(app) },
                        trailingBadge = if (app.key in hiddenKeys) strings.hiddenBadge else null,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(160),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            fadeOutSpec = tween(120)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun InAppSearchTargetRow(
    target: SearchTarget,
    iconCacheKey: String,
    circularIcons: Boolean,
    cachedIcon: ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val shape = if (circularIcons) CircleShape else RoundedCornerShape(10.dp)
    val appInfo = target.appInfo
    val iconBitmap by produceState(
        initialValue = cachedIcon,
        key1 = appInfo?.key ?: target.id,
        key2 = iconCacheKey
    ) {
        if (appInfo != null) {
            value = cachedIcon ?: loadIcon(appInfo)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(shape)
                .background(Color(0x22FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = iconBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = target.label,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = target.label,
                    tint = MnmlColors.PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = target.label,
            color = MnmlColors.PureWhite,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal
        )
    }
}
