package com.mnml.launcher.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionsSheet(
    app: AppInfo,
    isFavorite: Boolean,
    favoritesFull: Boolean = false,
    isHidden: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleHidden: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MnmlColors.SheetSurface,
        contentColor = MnmlColors.PureWhite,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = app.label,
                color = MnmlColors.PureWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0x1FFFFFFF))
            Spacer(modifier = Modifier.height(6.dp))

            val canToggleFav = isFavorite || !favoritesFull
            val favLabel = when {
                isFavorite -> strings.removeFromFavorites
                favoritesFull && strings.isCzech -> "Oblíbené jsou plné (8/8)"
                favoritesFull -> "Favorites full (8/8)"
                else -> strings.addToFavorites
            }
            SheetActionRow(
                icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                label = favLabel,
                tint = if (canToggleFav) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                enabled = canToggleFav,
                onClick = {
                    onToggleFavorite()
                    onDismiss()
                }
            )

            if (isFavorite && canMoveUp) {
                SheetActionRow(
                    icon = Icons.Rounded.ArrowUpward,
                    label = strings.moveUp,
                    onClick = {
                        onMoveUp()
                        onDismiss()
                    }
                )
            }

            if (isFavorite && canMoveDown) {
                SheetActionRow(
                    icon = Icons.Rounded.ArrowDownward,
                    label = strings.moveDown,
                    onClick = {
                        onMoveDown()
                        onDismiss()
                    }
                )
            }

            SheetActionRow(
                icon = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                label = if (isHidden) strings.showApp else strings.hideApp,
                onClick = onToggleHidden
            )

            SheetActionRow(
                icon = Icons.Rounded.Info,
                label = strings.appInfo,
                onClick = onAppInfo
            )

            SheetActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = strings.uninstall,
                tint = MnmlColors.BatteryLow,
                onClick = onUninstall
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MnmlColors.PureWhite,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 15.5.sp
        )
    }
}
