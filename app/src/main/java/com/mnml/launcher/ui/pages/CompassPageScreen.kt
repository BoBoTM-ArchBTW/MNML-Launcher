package com.mnml.launcher.ui.pages

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlinx.coroutines.awaitCancellation
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class InstrumentMode {
    COMPASS,
    LEVEL
}

/**
 * Pure B&W Compass & 2D Bubble Level powered strictly by hardware sensors (zero permissions).
 * Sensors register ONLY while this page is actively visible AND the launcher is RESUMED,
 * guaranteeing zero background battery drain and zero impact on AOD / power-button wake.
 */
@Composable
fun CompassPageScreen(
    isActivePage: Boolean,
    modifier: Modifier = Modifier
) {
    val isCz = LocalStrings.current.isCzech
    val layout = rememberMnmlWindowLayout()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var mode by remember { mutableStateOf(InstrumentMode.COMPASS) }
    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }
    var wasLevel by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner, isActivePage) {
        if (!isActivePage) return@LaunchedEffect
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            hasSensor = false
            return@LaunchedEffect
        }
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            hasSensor = false
            return@LaunchedEffect
        }

        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var lastAccel: FloatArray? = null
        var lastMag: FloatArray? = null
        var smoothSin = 0f
        var smoothCos = 1f
        var initialized = false

        fun currentDisplayRotation(): Int {
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.rotation
                } else {
                    @Suppress("DEPRECATION")
                    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation
                }
            }.getOrNull() ?: Surface.ROTATION_0
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val valid = when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        true
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        lastAccel = event.values.clone()
                        val m = lastMag
                        m != null && SensorManager.getRotationMatrix(rotMatrix, null, event.values, m)
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        lastMag = event.values.clone()
                        val a = lastAccel
                        a != null && SensorManager.getRotationMatrix(rotMatrix, null, a, event.values)
                    }
                    else -> false
                }
                if (!valid) return

                // Remap axes for landscape / reverse tablet orientations
                val matrixForOrientation = when (currentDisplayRotation()) {
                    Surface.ROTATION_90 -> {
                        SensorManager.remapCoordinateSystem(
                            rotMatrix,
                            SensorManager.AXIS_Y,
                            SensorManager.AXIS_MINUS_X,
                            remappedMatrix
                        )
                        remappedMatrix
                    }
                    Surface.ROTATION_180 -> {
                        SensorManager.remapCoordinateSystem(
                            rotMatrix,
                            SensorManager.AXIS_MINUS_X,
                            SensorManager.AXIS_MINUS_Y,
                            remappedMatrix
                        )
                        remappedMatrix
                    }
                    Surface.ROTATION_270 -> {
                        SensorManager.remapCoordinateSystem(
                            rotMatrix,
                            SensorManager.AXIS_MINUS_Y,
                            SensorManager.AXIS_X,
                            remappedMatrix
                        )
                        remappedMatrix
                    }
                    else -> rotMatrix
                }

                SensorManager.getOrientation(matrixForOrientation, orientation)
                val rawAzimuthRad = orientation[0]
                val s = sin(rawAzimuthRad.toDouble()).toFloat()
                val c = cos(rawAzimuthRad.toDouble()).toFloat()
                val alpha = 0.16f
                if (!initialized) {
                    smoothSin = s
                    smoothCos = c
                    initialized = true
                } else {
                    smoothSin += alpha * (s - smoothSin)
                    smoothCos += alpha * (c - smoothCos)
                }
                val deg = ((Math.toDegrees(kotlin.math.atan2(smoothSin.toDouble(), smoothCos.toDouble())) + 360.0) % 360.0).toFloat()
                azimuthDeg = deg

                val rawPitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                val rawRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                pitchDeg += 0.2f * (rawPitch - pitchDeg)
                rollDeg += 0.2f * (rawRoll - rollDeg)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                if (rotationSensor != null) {
                    sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
                } else {
                    accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
                    magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
                }
                awaitCancellation()
            } finally {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    val isDeadLevel = abs(pitchDeg) < 0.85f && abs(rollDeg) < 0.85f
    LaunchedEffect(mode, isDeadLevel) {
        if (mode == InstrumentMode.LEVEL && isDeadLevel && !wasLevel) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        wasLevel = isDeadLevel
    }

    @Composable
    fun ModeSwitcher(modifier: Modifier = Modifier) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                InstrumentMode.COMPASS to if (isCz) "Kompas" else "Compass",
                InstrumentMode.LEVEL to if (isCz) "Vodováha" else "Level"
            ).forEach { (tab, label) ->
                val selected = mode == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            mode = tab
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
                        fontSize = 13.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }

    @Composable
    fun CompassDial(dialModifier: Modifier) {
        val roundedDeg = (azimuthDeg.roundToInt() % 360 + 360) % 360
        val cardinal = cardinalLabel(roundedDeg, isCz)

        Box(
            modifier = dialModifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(999.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(1.dp, MnmlColors.SubtleBorder, RoundedCornerShape(999.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f

                // Fixed top lubber line (heading pointer)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x, center.y - radius - 8.dp.toPx()),
                    end = Offset(center.x, center.y - radius + 14.dp.toPx()),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Rotating dial ticks + North needle
                rotate(degrees = -azimuthDeg, pivot = center) {
                    for (deg in 0 until 360 step 5) {
                        val rad = Math.toRadians((deg - 90).toDouble())
                        val isMajor = deg % 90 == 0
                        val isMed = deg % 30 == 0
                        val tickLen = when {
                            isMajor -> 16.dp.toPx()
                            isMed -> 10.dp.toPx()
                            else -> 5.dp.toPx()
                        }
                        val startR = radius - 6.dp.toPx()
                        val endR = startR - tickLen
                        val start = Offset(
                            center.x + (startR * cos(rad)).toFloat(),
                            center.y + (startR * sin(rad)).toFloat()
                        )
                        val end = Offset(
                            center.x + (endR * cos(rad)).toFloat(),
                            center.y + (endR * sin(rad)).toFloat()
                        )
                        drawLine(
                            color = when {
                                deg == 0 -> Color.White
                                isMajor -> Color(0xCCFFFFFF)
                                isMed -> Color(0x77FFFFFF)
                                else -> Color(0x33FFFFFF)
                            },
                            start = start,
                            end = end,
                            strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // North triangle indicator
                    val tipY = center.y - radius + 30.dp.toPx()
                    val tri = Path().apply {
                        moveTo(center.x, tipY)
                        lineTo(center.x - 8.dp.toPx(), tipY + 14.dp.toPx())
                        lineTo(center.x + 8.dp.toPx(), tipY + 14.dp.toPx())
                        close()
                    }
                    drawPath(path = tri, color = Color.White)
                }

                // Inner crosshair circle
                drawCircle(
                    color = Color(0x28FFFFFF),
                    radius = radius * 0.42f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${roundedDeg}°",
                    color = MnmlColors.PureWhite,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Light,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                )
                Text(
                    text = cardinal,
                    color = MnmlColors.MutedWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }

    @Composable
    fun LevelDial(dialModifier: Modifier) {
        Box(
            modifier = dialModifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(999.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(
                    if (isDeadLevel) 1.6.dp else 1.dp,
                    if (isDeadLevel) MnmlColors.PureWhite else MnmlColors.SubtleBorder,
                    RoundedCornerShape(999.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f

                // Crosshair lines
                drawLine(
                    color = Color(0x30FFFFFF),
                    start = Offset(center.x - radius, center.y),
                    end = Offset(center.x + radius, center.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = Color(0x30FFFFFF),
                    start = Offset(center.x, center.y - radius),
                    end = Offset(center.x, center.y + radius),
                    strokeWidth = 1.dp.toPx()
                )

                // Concentric target rings
                drawCircle(
                    color = Color(0x28FFFFFF),
                    radius = radius * 0.65f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = if (isDeadLevel) Color.White else Color(0x66FFFFFF),
                    radius = radius * 0.22f,
                    center = center,
                    style = Stroke(width = if (isDeadLevel) 2.dp.toPx() else 1.2.dp.toPx())
                )

                // Bubble position (clamped within circle, 45° = full travel)
                val normX = (rollDeg / 45f).coerceIn(-1f, 1f)
                val normY = (-pitchDeg / 45f).coerceIn(-1f, 1f)
                val maxTravel = radius * 0.72f
                var bx = normX * maxTravel
                var by = normY * maxTravel
                val dist = kotlin.math.hypot(bx.toDouble(), by.toDouble()).toFloat()
                if (dist > maxTravel && dist > 0f) {
                    val scale = maxTravel / dist
                    bx *= scale
                    by *= scale
                }

                val bubbleCenter = Offset(center.x + bx, center.y + by)
                drawCircle(
                    color = if (isDeadLevel) Color.White else Color(0xCCFFFFFF),
                    radius = 22.dp.toPx(),
                    center = bubbleCenter
                )
                drawCircle(
                    color = if (isDeadLevel) MnmlColors.OnLight else Color.Black.copy(alpha = 0.25f),
                    radius = 4.dp.toPx(),
                    center = bubbleCenter
                )
            }
        }
    }

    @Composable
    fun LevelReadoutCard() {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                .padding(vertical = 14.dp, horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("X", color = MnmlColors.MutedWhite, fontSize = 11.sp)
                Text(
                    text = String.format(java.util.Locale.US, "%+.1f°", rollDeg),
                    color = MnmlColors.PureWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Y", color = MnmlColors.MutedWhite, fontSize = 11.sp)
                Text(
                    text = String.format(java.util.Locale.US, "%+.1f°", pitchDeg),
                    color = MnmlColors.PureWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isCz) "Stav" else "Status", color = MnmlColors.MutedWhite, fontSize = 11.sp)
                Text(
                    text = if (isDeadLevel) {
                        if (isCz) "ROVINA" else "LEVEL"
                    } else {
                        if (isCz) "SKLON" else "TILT"
                    },
                    color = if (isDeadLevel) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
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
                .widthIn(max = if (layout.isExpandedLandscape) 880.dp else 560.dp)
                .fillMaxSize()
                .padding(horizontal = if (layout.isExpandedLandscape) 24.dp else 18.dp)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isCz) "Kompas a vodováha" else "Compass & Level",
                color = MnmlColors.PureWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 14.dp)
            )

            if (layout.isExpandedLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!hasSensor) {
                            Text(
                                text = if (isCz) "Senzor orientace není v tomto zařízení dostupný." else "Orientation sensors unavailable on this device.",
                                color = MnmlColors.MutedWhite,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        } else if (mode == InstrumentMode.COMPASS) {
                            CompassDial(Modifier.fillMaxHeight(0.88f))
                        } else {
                            LevelDial(Modifier.fillMaxHeight(0.88f))
                        }
                    }

                    Column(
                        modifier = Modifier.weight(0.48f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ModeSwitcher()
                        Spacer(modifier = Modifier.height(22.dp))
                        if (hasSensor) {
                            if (mode == InstrumentMode.COMPASS) {
                                Text(
                                    text = if (isCz) "Bílá šipka na kotouči ukazuje sever (S)" else "White triangle on the dial points North (N)",
                                    color = MnmlColors.MutedWhite,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                LevelReadoutCard()
                            }
                        }
                    }
                }
            } else {
                ModeSwitcher()

                Spacer(modifier = Modifier.weight(0.5f))

                if (!hasSensor) {
                    Text(
                        text = if (isCz) "Senzor orientace není v tomto zařízení dostupný." else "Orientation sensors unavailable on this device.",
                        color = MnmlColors.MutedWhite,
                        fontSize = 14.sp
                    )
                } else if (mode == InstrumentMode.COMPASS) {
                    CompassDial(Modifier.widthIn(max = 340.dp).fillMaxWidth(0.84f))
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = if (isCz) "Bílá šipka na kotouči ukazuje sever (S)" else "White triangle on the dial points North (N)",
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp
                    )
                } else {
                    LevelDial(Modifier.widthIn(max = 340.dp).fillMaxWidth(0.84f))
                    Spacer(modifier = Modifier.height(22.dp))
                    LevelReadoutCard()
                }

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun cardinalLabel(deg: Int, isCzech: Boolean): String {
    val dirs = if (isCzech) {
        arrayOf("S", "SV", "V", "JV", "J", "JZ", "Z", "SZ")
    } else {
        arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    }
    val idx = (((deg + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
    return dirs[idx]
}
