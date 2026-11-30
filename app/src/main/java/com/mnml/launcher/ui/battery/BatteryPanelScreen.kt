package com.mnml.launcher.ui.battery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.battery.BatteryFormatter
import com.mnml.launcher.data.battery.BatteryLevelTier
import com.mnml.launcher.data.battery.DeviceBattery
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

/**
 * Left-page Battery Panel (swipe right from Home screen).
 * Styled to match the user's dark translucent card design and backed by [BatteryRepository],
 * ready for Phase 2 Firebase database synchronization.
 */
@Composable
fun BatteryPanelScreen(
    devices: List<DeviceBattery>,
    isCloudSynced: Boolean,
    nowMillis: Long,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        // Main frosted dark rounded card matching Screenshot 2
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 22.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.batteriesTitle,
                    color = MnmlColors.PureWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = strings.refreshNow,
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(items = devices, key = { it.id }) { device ->
                    BatteryDeviceRow(
                        device = device,
                        nowMillis = nowMillis
                    )
                }
            }

            if (!isCloudSynced) {
                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = Color(0x1FFFFFFF))
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudQueue,
                        contentDescription = null,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.firebaseComingSoon,
                            color = MnmlColors.SoftWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strings.firebaseComingSoonDetail,
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Subtle quick-access Settings pill at bottom of left panel
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MnmlColors.FrostedCard)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.settingsTitle,
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun BatteryDeviceRow(
    device: DeviceBattery,
    nowMillis: Long
) {
    val strings = LocalStrings.current
    val relative = BatteryFormatter.formatRelativeTime(
        lastUpdatedMillis = device.lastUpdatedMillis,
        nowMillis = nowMillis,
        isCzech = strings.isCzech
    )
    val subtitle = if (device.isCharging) "$relative · ${strings.charging}" else relative
    val pctColor = when (device.tier) {
        BatteryLevelTier.GOOD -> MnmlColors.BatteryGood
        BatteryLevelTier.MEDIUM -> MnmlColors.BatteryMedium
        BatteryLevelTier.LOW -> MnmlColors.BatteryLow
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                color = MnmlColors.PureWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = MnmlColors.MutedWhite,
                fontSize = 12.5.sp
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (device.isCharging) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = pctColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = "${device.percentage} %",
                color = pctColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
