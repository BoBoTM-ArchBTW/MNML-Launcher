package com.mnml.launcher.ui.home

import android.media.AudioManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DoNotDisturbOff
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.mnml.launcher.data.quicksettings.QuickSettingTile
import com.mnml.launcher.data.quicksettings.QuickSettingsUiState
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

fun quickSettingIconFor(
    tile: QuickSettingTile,
    isActive: Boolean = false,
    ringerMode: Int = AudioManager.RINGER_MODE_NORMAL
): ImageVector = when (tile) {
    QuickSettingTile.FLASHLIGHT -> if (isActive) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
    QuickSettingTile.WALLET -> Icons.Rounded.AccountBalanceWallet
    QuickSettingTile.DND -> if (isActive) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.DoNotDisturbOff
    QuickSettingTile.RINGER -> when (ringerMode) {
        AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
        AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
        else -> Icons.Rounded.NotificationsActive
    }
}

/**
 * Vertical column of circular Pure B&W Quick Settings buttons placed on the right side of the
 * phone Home screen opposite the favorite apps. Active states illuminate in crisp solid white.
 */
@Composable
fun HomeQuickSettingsColumn(
    tiles: List<QuickSettingTile>,
    quickSettings: QuickSettingsUiState,
    onTileClick: (QuickSettingTile) -> Unit,
    onTileLongClick: (QuickSettingTile) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        tiles.forEach { tile ->
            QuickSettingCircleButton(
                tile = tile,
                quickSettings = quickSettings,
                onTileClick = onTileClick,
                onTileLongClick = onTileLongClick
            )
        }
    }
}

/**
 * Horizontal row of circular Pure B&W Quick Settings buttons used in tablet landscape mode.
 */
@Composable
fun HomeQuickSettingsRow(
    tiles: List<QuickSettingTile>,
    quickSettings: QuickSettingsUiState,
    onTileClick: (QuickSettingTile) -> Unit,
    onTileLongClick: (QuickSettingTile) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tiles.forEach { tile ->
            QuickSettingCircleButton(
                tile = tile,
                quickSettings = quickSettings,
                onTileClick = onTileClick,
                onTileLongClick = onTileLongClick
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickSettingCircleButton(
    tile: QuickSettingTile,
    quickSettings: QuickSettingsUiState,
    onTileClick: (QuickSettingTile) -> Unit,
    onTileLongClick: (QuickSettingTile) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isCz = LocalStrings.current.isCzech
    val isActive = tile in quickSettings.activeTiles
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "qs_press_${tile.id}"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isActive) MnmlColors.PureWhite else MnmlColors.FrostedCard,
        animationSpec = tween(170),
        label = "qs_bg_${tile.id}"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) MnmlColors.OnLight else MnmlColors.SoftWhite,
        animationSpec = tween(170),
        label = "qs_tint_${tile.id}"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) Color.Transparent else Color(0x2EFFFFFF),
        animationSpec = tween(170),
        label = "qs_border_${tile.id}"
    )

    Box(
        modifier = Modifier
            .size(46.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(bgColor)
            .border(0.85.dp, borderColor, CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTileClick(tile)
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTileLongClick(tile)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = quickSettingIconFor(
                tile = tile,
                isActive = isActive,
                ringerMode = quickSettings.ringerMode
            ),
            contentDescription = tile.label(isCz),
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
    }
}
