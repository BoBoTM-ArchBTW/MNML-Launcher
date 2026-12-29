package com.mnml.launcher.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.pages.ConverterCategory
import com.mnml.launcher.data.pages.ConverterUnit
import com.mnml.launcher.data.pages.UnitConverterEngine
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlinx.coroutines.delay

@Composable
fun ConverterPageScreen(
    modifier: Modifier = Modifier
) {
    val isCz = LocalStrings.current.isCzech
    val layout = rememberMnmlWindowLayout()
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    var category by remember { mutableStateOf(ConverterCategory.LENGTH) }
    val units = remember(category) { UnitConverterEngine.unitsFor(category) }
    var fromUnit by remember(category) { mutableStateOf(UnitConverterEngine.defaultPair(category).first) }
    var toUnit by remember(category) { mutableStateOf(UnitConverterEngine.defaultPair(category).second) }
    var inputText by remember { mutableStateOf("1") }
    var copied by remember { mutableStateOf(false) }

    val numericInput = inputText.toDoubleOrNull()
    val formattedOutput = remember(numericInput, fromUnit, toUnit) {
        if (numericInput == null) {
            "—"
        } else {
            UnitConverterEngine.formatResult(
                UnitConverterEngine.convert(numericInput, fromUnit, toUnit)
            )
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_300L)
            copied = false
        }
    }

    fun onKeypad(key: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (key) {
            "C" -> inputText = "0"
            "DEL" -> {
                val dropped = inputText.dropLast(1)
                inputText = if (dropped.isEmpty() || dropped == "-") "0" else dropped
            }
            "±" -> {
                inputText = if (inputText.startsWith("-")) {
                    inputText.removePrefix("-")
                } else if (inputText != "0") {
                    "-$inputText"
                } else {
                    inputText
                }
            }
            "." -> {
                if ('.' !in inputText) {
                    inputText = "$inputText."
                }
            }
            else -> {
                inputText = if (inputText == "0") key else (inputText + key).take(12)
            }
        }
    }

    @Composable
    fun ConversionCards() {
        UnitCard(
            label = if (isCz) "Z" else "From",
            valueText = inputText,
            selectedUnit = fromUnit,
            allUnits = units,
            isCzech = isCz,
            onSelectUnit = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                fromUnit = it
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.PureWhite)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val oldFrom = fromUnit
                        fromUnit = toUnit
                        toUnit = oldFrom
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = if (isCz) "Prohodit" else "Swap",
                    tint = MnmlColors.OnLight,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        UnitCard(
            label = if (isCz) "Na" else "To",
            valueText = formattedOutput,
            selectedUnit = toUnit,
            allUnits = units,
            isCzech = isCz,
            highlightValue = true,
            copied = copied,
            onCopy = {
                if (formattedOutput != "—") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    clipboard.setText(AnnotatedString("$formattedOutput ${toUnit.symbol}"))
                    copied = true
                }
            },
            onSelectUnit = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                toUnit = it
            }
        )
    }

    @Composable
    fun ConverterKeypad(fillHeight: Boolean, modifier: Modifier = Modifier) {
        val rows = listOf(
            listOf("7", "8", "9", "DEL"),
            listOf("4", "5", "6", "C"),
            listOf("1", "2", "3", "±"),
            listOf("0", ".", "", "")
        )
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEachIndexed { rowIdx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.weight(1f) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val btnMod = if (fillHeight) Modifier.fillMaxHeight() else Modifier
                    if (rowIdx == 3) {
                        KeypadButton(
                            label = "0",
                            isAction = false,
                            modifier = btnMod.weight(2f),
                            onClick = { onKeypad("0") }
                        )
                        KeypadButton(
                            label = ".",
                            isAction = false,
                            modifier = btnMod.weight(1f),
                            onClick = { onKeypad(".") }
                        )
                        KeypadButton(
                            label = "100",
                            isAction = true,
                            modifier = btnMod.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inputText = "100"
                            }
                        )
                    } else {
                        row.forEach { key ->
                            val isAction = key in setOf("DEL", "C", "±")
                            KeypadButton(
                                label = key,
                                isAction = isAction,
                                modifier = btnMod.weight(1f),
                                onClick = { onKeypad(key) }
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (layout.isExpandedLandscape) 960.dp else 560.dp)
                .fillMaxSize()
                .padding(horizontal = if (layout.isExpandedLandscape) 24.dp else 18.dp)
                .padding(bottom = 14.dp)
        ) {
            Text(
                text = if (isCz) "Převodník jednotek" else "Unit Converter",
                color = MnmlColors.PureWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 14.dp)
            )

            // Category pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConverterCategory.entries.forEach { cat ->
                    val selected = cat == category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) MnmlColors.PureWhite else MnmlColors.FrostedCardStrong)
                            .border(
                                0.75.dp,
                                if (selected) Color.Transparent else MnmlColors.SubtleBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                category = cat
                            }
                            .padding(horizontal = 13.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = cat.label(isCz),
                            color = if (selected) MnmlColors.OnLight else MnmlColors.SoftWhite,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (layout.isExpandedLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        ConversionCards()
                    }
                    ConverterKeypad(
                        fillHeight = true,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )
                }
            } else {
                ConversionCards()
                Spacer(modifier = Modifier.weight(1f))
                ConverterKeypad(fillHeight = false)
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun UnitCard(
    label: String,
    valueText: String,
    selectedUnit: ConverterUnit,
    allUnits: List<ConverterUnit>,
    isCzech: Boolean,
    highlightValue: Boolean = false,
    copied: Boolean = false,
    onCopy: (() -> Unit)? = null,
    onSelectUnit: (ConverterUnit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.8.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label · ${selectedUnit.name(isCzech)}",
                color = MnmlColors.MutedWhite,
                fontSize = 11.5.sp,
                modifier = Modifier.weight(1f)
            )
            if (onCopy != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x18FFFFFF))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (copied) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = valueText,
                color = if (highlightValue) MnmlColors.PureWhite else MnmlColors.SoftWhite,
                fontSize = 30.sp,
                fontWeight = if (highlightValue) FontWeight.SemiBold else FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = selectedUnit.symbol,
                color = MnmlColors.MutedWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            allUnits.forEach { unit ->
                val isPicked = unit.id == selectedUnit.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isPicked) MnmlColors.PureWhite else Color(0x16FFFFFF))
                        .clickable { onSelectUnit(unit) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = unit.symbol,
                        color = if (isPicked) MnmlColors.OnLight else MnmlColors.SoftWhite,
                        fontSize = 12.sp,
                        fontWeight = if (isPicked) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    isAction: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isAction) MnmlColors.ElevatedSurface.copy(alpha = 0.88f) else MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (label == "DEL") {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = "Backspace",
                tint = MnmlColors.SoftWhite,
                modifier = Modifier.size(19.dp)
            )
        } else {
            Text(
                text = label,
                color = MnmlColors.PureWhite,
                fontSize = if (label == "100") 15.sp else 20.sp,
                fontWeight = if (isAction) FontWeight.Medium else FontWeight.Normal,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}
