package com.mnml.launcher.ui.home

import android.graphics.Rect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRowItem(
    app: AppInfo,
    iconCacheKey: String,
    circularIcons: Boolean,
    cachedIcon: ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp,
    showIcon: Boolean = true,
    compactHitbox: Boolean = false,
    trailingBadge: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClickWithBounds: ((Rect?) -> Unit)? = null
) {
    val iconShape = if (circularIcons) CircleShape else RoundedCornerShape(12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "app_row_press"
    )
    var iconBounds by remember { mutableStateOf<Rect?>(null) }
    var rowBounds by remember { mutableStateOf<Rect?>(null) }

    val iconBitmap by produceState(
        initialValue = cachedIcon,
        key1 = app.key,
        key2 = iconCacheKey
    ) {
        if (showIcon) {
            value = cachedIcon ?: loadIcon(app)
        }
    }

    val clickableRowModifier = Modifier
        .then(
            if (compactHitbox && trailingBadge == null && trailingContent == null) {
                // Hitbox extends to ~half screen width or the end of longer app names,
                // leaving the right side open for double-tap lock & long-press Settings!
                Modifier.widthIn(min = 156.dp)
            } else {
                Modifier.fillMaxWidth()
            }
        )
        .onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            rowBounds = Rect(
                b.left.roundToInt(),
                b.top.roundToInt(),
                b.right.roundToInt(),
                b.bottom.roundToInt()
            )
        }
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(RoundedCornerShape(14.dp))
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                if (onClickWithBounds != null) {
                    onClickWithBounds(if (showIcon) (iconBounds ?: rowBounds) else rowBounds)
                } else {
                    onClick()
                }
            },
            onLongClick = onLongClick
        )
        .padding(
            start = 4.dp,
            end = if (compactHitbox) 16.dp else 4.dp,
            top = if (showIcon) 9.dp else 13.dp,
            bottom = if (showIcon) 9.dp else 13.dp
        )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = clickableRowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showIcon) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            iconBounds = Rect(
                                b.left.roundToInt(),
                                b.top.roundToInt(),
                                b.right.roundToInt(),
                                b.bottom.roundToInt()
                            )
                        }
                        .clip(iconShape),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = iconBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = app.label,
                            modifier = Modifier.size(iconSize)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(iconSize)
                                .background(Color(0x33FFFFFF), iconShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = app.sectionLetter.toString(),
                                color = MnmlColors.PureWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))
            }

            Text(
                text = app.label,
                modifier = if (compactHitbox && trailingBadge == null && trailingContent == null) {
                    Modifier
                } else {
                    Modifier.weight(1f)
                },
                style = TextStyle(
                    fontFamily = com.mnml.launcher.ui.theme.LocalAppFontFamily.current,
                    color = MnmlColors.PureWhite,
                    fontSize = if (showIcon) 16.sp else 19.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = if (showIcon) 0.1.sp else 0.2.sp,
                    shadow = WallpaperTextShadow
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (trailingBadge != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trailingBadge,
                    color = MnmlColors.MutedWhite,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .background(Color(0x33FFFFFF), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingContent()
            }
        }
    }
}
