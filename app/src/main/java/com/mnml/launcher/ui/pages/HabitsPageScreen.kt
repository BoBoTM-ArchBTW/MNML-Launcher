package com.mnml.launcher.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.pages.HabitItem
import com.mnml.launcher.data.pages.HabitsLogic
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun HabitsPageScreen(
    habits: List<HabitItem>,
    onAddHabit: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onDeleteHabit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCz = LocalStrings.current.isCzech
    val haptic = LocalHapticFeedback.current
    var draftTitle by remember { mutableStateOf("") }

    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }
    val last7 = remember(today) { HabitsLogic.lastNDays(7, today) }
    val doneToday = habits.count { todayIso in it.completedDays }

    fun submitDraft() {
        val text = draftTitle.trim()
        if (text.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onAddHabit(text)
            draftTitle = ""
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .padding(horizontal = 18.dp)
                .padding(bottom = 14.dp)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isCz) "Denní návyky" else "Daily Habits",
                color = MnmlColors.PureWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (habits.isEmpty()) {
                    if (isCz) "Přidej si první denní návyk" else "Add your first daily habit"
                } else {
                    if (isCz) "$doneToday / ${habits.size} splněno dnes" else "$doneToday / ${habits.size} done today"
                },
                color = MnmlColors.MutedWhite,
                fontSize = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }

        // Quick Add Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.8.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (draftTitle.isEmpty()) {
                    Text(
                        text = if (isCz) "Nový návyk (např. 2L vody, čtení)..." else "New habit (e.g. Drink water, Read)...",
                        color = MnmlColors.MutedWhite,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it.take(48) },
                    singleLine = true,
                    textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                        color = MnmlColors.PureWhite,
                        fontSize = 14.5.sp
                    ),
                    cursorBrush = SolidColor(MnmlColors.PureWhite),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitDraft() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (draftTitle.isNotBlank()) MnmlColors.PureWhite else Color(0x1FFFFFFF))
                    .clickable(enabled = draftTitle.isNotBlank()) { submitDraft() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (isCz) "Přidat" else "Add",
                    tint = if (draftTitle.isNotBlank()) MnmlColors.OnLight else MnmlColors.MutedWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (habits.isEmpty()) {
            // Suggested quick-start monochrome chips
            val suggestions = if (isCz) {
                listOf("Vypít 2L vody", "15 min čtení", "Procházka", "Cvičení")
            } else {
                listOf("Drink 2L water", "Read 15 min", "Walk outside", "Workout")
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MnmlColors.FrostedCard)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = if (isCz) "Rychlé nápady" else "Quick ideas",
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(10.dp))
                suggestions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { idea ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x16FFFFFF))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAddHabit(idea)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "+ $idea",
                                    color = MnmlColors.SoftWhite,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = habits, key = { it.id }) { habit ->
                    val isDone = todayIso in habit.completedDays
                    val streak = HabitsLogic.calculateStreak(habit.completedDays, today)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MnmlColors.FrostedCardStrong)
                            .border(
                                if (isDone) 1.dp else 0.75.dp,
                                if (isDone) Color(0x66FFFFFF) else MnmlColors.SubtleBorder,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleHabitToday(habit.id)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isDone) MnmlColors.PureWhite else Color.Transparent)
                                    .border(
                                        1.5.dp,
                                        if (isDone) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MnmlColors.OnLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = habit.title,
                                color = if (isDone) MnmlColors.PureWhite else MnmlColors.SoftWhite,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (streak > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDone) MnmlColors.PureWhite else Color(0x22FFFFFF))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${streak}d",
                                        color = if (isDone) MnmlColors.OnLight else MnmlColors.SoftWhite,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDeleteHabit(habit.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = if (isCz) "Smazat" else "Delete",
                                    tint = MnmlColors.MutedWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 7-day monochrome dot strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            last7.forEach { day ->
                                val completed = day.toString() in habit.completedDays
                                val isToday = day == today
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(if (completed) MnmlColors.PureWhite else Color.Transparent)
                                            .border(
                                                if (isToday) 1.3.dp else 0.85.dp,
                                                if (completed || isToday) MnmlColors.PureWhite else Color(0x40FFFFFF),
                                                CircleShape
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = shortWeekday(day.dayOfWeek, isCz),
                                        color = if (isToday) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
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

private fun shortWeekday(day: DayOfWeek, isCzech: Boolean): String = if (isCzech) {
    when (day) {
        DayOfWeek.MONDAY -> "Po"
        DayOfWeek.TUESDAY -> "Út"
        DayOfWeek.WEDNESDAY -> "St"
        DayOfWeek.THURSDAY -> "Čt"
        DayOfWeek.FRIDAY -> "Pá"
        DayOfWeek.SATURDAY -> "So"
        DayOfWeek.SUNDAY -> "Ne"
    }
} else {
    when (day) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "T"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "S"
    }
}
