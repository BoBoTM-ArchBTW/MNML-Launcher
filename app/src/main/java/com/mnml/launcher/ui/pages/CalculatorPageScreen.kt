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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.pages.CalcHistoryEntry
import com.mnml.launcher.data.pages.CalculatorEngine
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlinx.coroutines.delay

@Composable
fun CalculatorPageScreen(
    modifier: Modifier = Modifier
) {
    val isCz = LocalStrings.current.isCzech
    val layout = rememberMnmlWindowLayout()
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    var expression by remember { mutableStateOf("") }
    var justEvaluated by remember { mutableStateOf(false) }
    var errorFlash by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<CalcHistoryEntry>>(emptyList()) }

    val livePreview = remember(expression) {
        if (expression.isBlank()) null else CalculatorEngine.evaluateFormatted(expression)
    }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            delay(1_400L)
            copiedNotice = false
        }
    }

    LaunchedEffect(errorFlash) {
        if (errorFlash) {
            delay(1_100L)
            errorFlash = false
        }
    }

    fun onKey(token: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorFlash = false
        when (token) {
            "C" -> {
                expression = ""
                justEvaluated = false
            }
            "DEL" -> {
                expression = expression.dropLast(1)
                justEvaluated = false
            }
            "()" -> {
                val paren = CalculatorEngine.nextParenthesis(expression)
                if (justEvaluated && paren == "(") {
                    expression = "("
                    justEvaluated = false
                } else {
                    expression = CalculatorEngine.appendToken(expression, paren)
                    justEvaluated = false
                }
            }
            "=" -> {
                if (expression.isBlank()) return
                val result = CalculatorEngine.evaluateFormatted(expression)
                if (result != null) {
                    if (expression != result) {
                        history = (listOf(CalcHistoryEntry(expression, result)) + history).take(12)
                    }
                    expression = result
                    justEvaluated = true
                } else {
                    errorFlash = true
                }
            }
            else -> {
                val isDigitOrDot = token.firstOrNull()?.let { it.isDigit() || it == '.' } == true
                if (justEvaluated && isDigitOrDot) {
                    expression = if (token == ".") "0." else token
                    justEvaluated = false
                } else {
                    expression = CalculatorEngine.appendToken(expression, token)
                    justEvaluated = false
                }
            }
        }
    }

    val keypadRows = remember {
        listOf(
            listOf("C", "()", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "DEL", "=")
        )
    }

    @Composable
    fun DisplayCard() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.85.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.End
        ) {
            val exprScroll = rememberScrollState()
            LaunchedEffect(expression) {
                exprScroll.animateScrollTo(exprScroll.maxValue)
            }
            Text(
                text = expression.ifEmpty { "0" },
                color = MnmlColors.PureWhite,
                fontSize = if (expression.length > 14) 28.sp else 38.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(exprScroll),
                textAlign = TextAlign.End
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val copyValue = livePreview ?: expression.takeIf { it.isNotBlank() }
                if (copyValue != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x18FFFFFF))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                clipboard.setText(AnnotatedString(copyValue))
                                copiedNotice = true
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (copiedNotice) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = if (copiedNotice) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (copiedNotice) {
                                if (isCz) "Zkopírováno" else "Copied"
                            } else {
                                if (isCz) "Kopírovat" else "Copy"
                            },
                            color = if (copiedNotice) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                            fontSize = 11.5.sp
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Text(
                    text = when {
                        errorFlash -> if (isCz) "Chyba" else "Error"
                        livePreview != null && livePreview != expression -> "= $livePreview"
                        else -> ""
                    },
                    color = if (errorFlash) MnmlColors.BatteryLow else MnmlColors.MutedWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }

    @Composable
    fun KeypadGrid(fillHeight: Boolean, modifier: Modifier = Modifier) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            keypadRows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.weight(1f) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { key ->
                        val isEquals = key == "="
                        val isOperator = key in setOf("÷", "×", "-", "+", "%", "()")
                        val isClear = key == "C"
                        val bg = when {
                            isEquals -> MnmlColors.PureWhite
                            isOperator || isClear -> MnmlColors.ElevatedSurface.copy(alpha = 0.88f)
                            else -> MnmlColors.FrostedCardStrong
                        }
                        val fg = when {
                            isEquals -> MnmlColors.OnLight
                            isClear -> MnmlColors.SoftWhite
                            isOperator -> MnmlColors.PureWhite
                            else -> MnmlColors.PureWhite
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.height(62.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .background(bg)
                                .border(
                                    0.75.dp,
                                    if (isEquals) Color.Transparent else MnmlColors.SubtleBorder,
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { onKey(key) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (key == "DEL") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Backspace",
                                    tint = MnmlColors.SoftWhite,
                                    modifier = Modifier.size(21.dp)
                                )
                            } else {
                                Text(
                                    text = key,
                                    color = fg,
                                    fontSize = if (isOperator || isEquals) 24.sp else 22.sp,
                                    fontWeight = if (isEquals || isOperator) FontWeight.SemiBold else FontWeight.Normal,
                                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                )
                            }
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
            // Centered header matching Widgets & Notes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isCz) "Kalkulačka" else "Calculator",
                    color = MnmlColors.PureWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                if (history.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MnmlColors.FrostedCard)
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                history = emptyList()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MnmlColors.MutedWhite,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isCz) "Historie" else "Clear",
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            if (layout.isExpandedLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // Left: History + Display
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    ) {
                        if (history.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                reverseLayout = true,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(history) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MnmlColors.FrostedCard.copy(alpha = 0.55f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expression = item.result
                                                justEvaluated = true
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.expression,
                                            color = MnmlColors.MutedWhite,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "= ${item.result}",
                                            color = MnmlColors.SoftWhite,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        DisplayCard()
                    }

                    // Right: Responsive full-height keypad
                    KeypadGrid(
                        fillHeight = true,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Compact history strip
                if (history.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.9f),
                        reverseLayout = true,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(history) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MnmlColors.FrostedCard.copy(alpha = 0.55f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        expression = item.result
                                        justEvaluated = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.expression,
                                    color = MnmlColors.MutedWhite,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "= ${item.result}",
                                    color = MnmlColors.SoftWhite,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Spacer(modifier = Modifier.weight(0.55f))
                }

                DisplayCard()

                Spacer(modifier = Modifier.height(14.dp))

                KeypadGrid(fillHeight = false)
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
