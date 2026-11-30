package com.mnml.launcher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRowItem(
    app: AppInfo,
    iconCacheKey: String,
    circularIcons: Boolean,
    cachedIcon: ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp,
    trailingBadge: String? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val iconShape = if (circularIcons) CircleShape else RoundedCornerShape(12.dp)

    val iconBitmap by produceState(
        initialValue = cachedIcon,
        key1 = app.key,
        key2 = iconCacheKey
    ) {
        value = cachedIcon ?: loadIcon(app)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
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

        Text(
            text = app.label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = MnmlColors.PureWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.1.sp,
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
