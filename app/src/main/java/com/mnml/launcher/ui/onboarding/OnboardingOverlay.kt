package com.mnml.launcher.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.prefs.AppLanguage
import com.mnml.launcher.ui.LauncherUiState
import com.mnml.launcher.ui.home.AlphabetWaveMath
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Concise 4-step Pure B&W Onboarding shown once on first launch (and replayable from Settings).
 * Covers: Welcome + language toggle, live animated Alphabet Wave demo, Gestures + how to open Settings,
 * and optional 1-tap setup (Default Launcher, Favorites, Vinyl Media Player, Double-Tap Lock).
 */
@Composable
fun OnboardingOverlay(
    state: LauncherUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isCz = strings.isCzech
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
    ) {
        // Top bar: EN / CS quick switch + Skip button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MnmlColors.CardSurface)
                    .border(0.75.dp, MnmlColors.SubtleBorder, CircleShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LangMiniPill(
                    label = "EN",
                    selected = state.preferences.language == AppLanguage.ENGLISH,
                    onClick = { onLanguageChange(AppLanguage.ENGLISH) }
                )
                LangMiniPill(
                    label = "CS",
                    selected = state.preferences.language == AppLanguage.CZECH,
                    onClick = { onLanguageChange(AppLanguage.CZECH) }
                )
            }

            Text(
                text = if (isCz) "Přeskočit" else "Skip",
                color = MnmlColors.MutedWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onComplete)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Main 4-page Onboarding Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> WelcomeSlide(isCz = isCz)
                1 -> AlphabetWaveDemoSlide(isCz = isCz)
                2 -> GesturesAndSettingsSlide(isCz = isCz)
                else -> QuickSetupSlide(
                    state = state,
                    isCz = isCz,
                    onOpenDefaultHome = onOpenDefaultHome,
                    onOpenFavoritesPicker = onOpenFavoritesPicker,
                    onOpenNotificationListenerSettings = onOpenNotificationListenerSettings,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                )
            }
        }

        // Bottom controls: animated pill dots + Back / Next / Start button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Animated Page Indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { idx ->
                    val selected = pagerState.currentPage == idx
                    val width by animateDpAsState(
                        targetValue = if (selected) 24.dp else 7.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (selected) MnmlColors.PureWhite else Color(0xFF33333A))
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (pagerState.currentPage > 0) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MnmlColors.CardSurface)
                            .border(0.75.dp, MnmlColors.SubtleBorder, CircleShape)
                            .clickable {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                val isLast = pagerState.currentPage == 3
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MnmlColors.PureWhite)
                        .clickable {
                            if (isLast) {
                                onComplete()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            isLast && isCz -> "Začít používat MNML"
                            isLast -> "Start using MNML"
                            isCz -> "Další"
                            else -> "Next"
                        },
                        color = MnmlColors.OnLight,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LangMiniPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// --- Slide 1: Welcome ---

@Composable
private fun WelcomeSlide(isCz: Boolean) {
    val infinite = rememberInfiniteTransition(label = "welcome_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_ring"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(190.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f + 0.07f * pulse),
                    radius = r * (0.86f + 0.10f * pulse),
                    style = Stroke(width = 1.4f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f + 0.10f * (1f - pulse)),
                    radius = r * (0.64f + 0.06f * pulse),
                    style = Stroke(width = 1.6f)
                )
            }

            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.CardSurface)
                    .border(1.2.dp, Color(0x44FFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M",
                    color = MnmlColors.PureWhite,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = if (isCz) "Vítej v MNML" else "Welcome to MNML",
            color = MnmlColors.PureWhite,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.5).sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isCz) {
                "Čistá, rychlá plocha bez rušivého šumu.\nUkážeme ti vše důležité za 15 vteřin."
            } else {
                "A calm, focused home screen built for one-handed speed.\nEverything you need to know in 15 seconds."
            },
            color = MnmlColors.MutedWhite,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(26.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeatureTagPill(if (isCz) "Jednou rukou" else "One-handed")
            FeatureTagPill(if (isCz) "Widgety & Poznámky" else "Widgets & Notes")
            FeatureTagPill(if (isCz) "Černobílý styl" else "Pure B&W")
        }
    }
}

@Composable
private fun FeatureTagPill(label: String) {
    Text(
        text = label,
        color = MnmlColors.SoftWhite,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .background(MnmlColors.CardSurface)
            .border(0.75.dp, MnmlColors.SubtleBorder, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// --- Slide 2: Live Animated Alphabet Wave Demo ---

@Composable
private fun AlphabetWaveDemoSlide(isCz: Boolean) {
    val demoItems = remember {
        listOf(
            'A' to "Alarm",
            'C' to "Calendar",
            'G' to "Gallery",
            'M' to "Messages",
            'N' to "Notes",
            'P' to "Photos",
            'S' to "Spotify",
            'T' to "Tesla",
            'W' to "WhatsApp",
            'Y' to "YouTube"
        )
    }

    val infinite = rememberInfiniteTransition(label = "alpha_demo")
    val fingerPos by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = (demoItems.size - 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "demo_finger_y"
    )
    val inwardPull by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "demo_inward_pull"
    )

    val activeIdx = fingerPos.roundToInt().coerceIn(0, demoItems.lastIndex)
    val activePair = demoItems[activeIdx]
    val density = LocalDensity.current
    val baseWavePx = with(density) { (44f + inwardPull).dp.toPx() }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Stylized phone frame preview with real Gaussian alphabet wave
        Box(
            modifier = Modifier
                .width(235.dp)
                .height(310.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(MnmlColors.CardSurface)
                .border(1.2.dp, Color(0x33FFFFFF), RoundedCornerShape(30.dp))
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            // Left preview: live matching letter & app pill
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(end = 56.dp),
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedContent(
                    targetState = activePair,
                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                    label = "demo_app_preview"
                ) { (letter, appName) ->
                    Column {
                        Text(
                            text = letter.toString(),
                            color = MnmlColors.PureWhite,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MnmlColors.ElevatedSurface)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MnmlColors.PureWhite),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter.toString(),
                                    color = MnmlColors.OnLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = appName,
                                color = MnmlColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Right edge: live Gaussian wave alphabet rail
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(26.dp)
                    .graphicsLayer { clip = false },
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                demoItems.forEachIndexed { idx, (letter, _) ->
                    val isExact = idx == activeIdx
                    val wave = AlphabetWaveMath.compute(
                        itemIndex = idx,
                        fingerIndex = fingerPos,
                        waveProgress = 1f,
                        isExactActive = isExact
                    )
                    Box(
                        modifier = Modifier.graphicsLayer {
                            translationX = -wave.shiftFraction * baseWavePx
                            scaleX = wave.scale
                            scaleY = wave.scale
                            alpha = wave.alpha
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter.toString(),
                            color = if (isExact) MnmlColors.PureWhite else MnmlColors.SoftWhite,
                            fontSize = 11.sp,
                            fontWeight = if (isExact) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = if (isCz) "Abeceda jedním palcem" else "One-Handed Alphabet",
            color = MnmlColors.PureWhite,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isCz) {
                "Přejeď po levém nebo pravém okraji obrazovky a okamžitě najdeš jakoukoli aplikaci. Posunem prstu dovnitř odtáhneš vlnu dál od palce."
            } else {
                "Slide along either screen edge to jump to any app instantly. Pull your finger inward to shift the wave comfortably away from your thumb."
            },
            color = MnmlColors.MutedWhite,
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
    }
}

// --- Slide 3: Gestures, Three Spaces & How to Open Settings ---

@Composable
private fun GesturesAndSettingsSlide(isCz: Boolean) {
    val infinite = rememberInfiniteTransition(label = "spaces_slide")
    val activeSpaceFloat by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "space_index"
    )
    val activeSpace = activeSpaceFloat.roundToInt().coerceIn(0, 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Animated 3-space visual bar: Widgets ← Home → Notes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MnmlColors.CardSurface)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val labels = if (isCz) {
                listOf("← Widgety", "Plocha", "Poznámky →")
            } else {
                listOf("← Widgets", "Home", "Notes →")
            }
            labels.forEachIndexed { idx, label ->
                val selected = idx == activeSpace
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Crisp B&W Gesture Guide Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MnmlColors.CardSurface)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(22.dp))
        ) {
            GestureGuideRow(
                icon = Icons.Rounded.Settings,
                highlighted = true,
                title = if (isCz) "Podrž prázdné místo na ploše" else "Long-press empty home space",
                subtitle = if (isCz) "Otevře Nastavení MNML (tapety, ikony, aktualizace)" else "Opens MNML Settings (wallpapers, icons, updates)"
            )
            HorizontalDivider(color = MnmlColors.Divider, modifier = Modifier.padding(horizontal = 16.dp))
            GestureGuideRow(
                icon = Icons.Rounded.Schedule,
                highlighted = false,
                title = if (isCz) "Podrž hodiny" else "Long-press the clock",
                subtitle = if (isCz) "Živá úprava stylu, velikosti a zarovnání hodin" else "Live-preview editor for clock style, size & widgets"
            )
            HorizontalDivider(color = MnmlColors.Divider, modifier = Modifier.padding(horizontal = 16.dp))
            GestureGuideRow(
                icon = Icons.Rounded.SwipeVertical,
                highlighted = false,
                title = if (isCz) "Přejeď nahoru / dolů" else "Swipe up / down",
                subtitle = if (isCz) "Rychlé hledání aplikací / Stažení panelu oznámení" else "Quick Search / Pull down Notification Shade"
            )
            HorizontalDivider(color = MnmlColors.Divider, modifier = Modifier.padding(horizontal = 16.dp))
            GestureGuideRow(
                icon = Icons.Rounded.TouchApp,
                highlighted = false,
                title = if (isCz) "Dvojklik do prázdna" else "Double-tap empty space",
                subtitle = if (isCz) "Okamžitě zamkne a vypne obrazovku" else "Instantly locks and turns off the screen"
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = if (isCz) "Gesta a tři obrazovky" else "Gestures & Three Spaces",
            color = MnmlColors.PureWhite,
            fontSize = 23.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isCz) {
                "Vlevo máš prostor pro widgety, vpravo rychlé poznámky a checklist."
            } else {
                "Swipe right for your 4-column Widget space, or left for local Notes & Checklist."
            },
            color = MnmlColors.MutedWhite,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun GestureGuideRow(
    icon: ImageVector,
    highlighted: Boolean,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (highlighted) MnmlColors.PureWhite else MnmlColors.ElevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MnmlColors.OnLight else MnmlColors.PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MnmlColors.PureWhite,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                color = MnmlColors.MutedWhite,
                fontSize = 12.5.sp,
                lineHeight = 16.sp
            )
        }
    }
}

// --- Slide 4: Optional 1-Tap Quick Setup ---

@Composable
private fun QuickSetupSlide(
    state: LauncherUiState,
    isCz: Boolean,
    onOpenDefaultHome: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isCz) "Rychlé nastavení" else "Quick Setup",
            color = MnmlColors.PureWhite,
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isCz) {
                "Všechno je volitelné a můžeš to kdykoli změnit v Nastavení."
            } else {
                "Everything here is optional and can be changed anytime in Settings."
            },
            color = MnmlColors.MutedWhite,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MnmlColors.CardSurface)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(22.dp))
        ) {
            SetupActionRow(
                icon = Icons.Rounded.Home,
                title = if (isCz) "Nastavit jako výchozí plochu" else "Set as default launcher",
                subtitle = when {
                    state.isDefaultHome && isCz -> "MNML je výchozí launcher"
                    state.isDefaultHome -> "MNML is your default launcher"
                    isCz -> "Otevře výběr výchozí domovské aplikace"
                    else -> "Opens Android default Home selector"
                },
                isDone = state.isDefaultHome,
                onClick = onOpenDefaultHome
            )
            HorizontalDivider(color = MnmlColors.Divider, modifier = Modifier.padding(horizontal = 16.dp))
            SetupActionRow(
                icon = Icons.Rounded.Star,
                title = if (isCz) "Vybrat oblíbené aplikace" else "Pick favorite apps",
                subtitle = if (state.favoriteApps.isNotEmpty()) {
                    if (isCz) "Vybráno: ${state.favoriteApps.size}" else "${state.favoriteApps.size} selected"
                } else {
                    if (isCz) "Rychlý přístup přímo na domovské obrazovce" else "Pin your daily apps to the home screen"
                },
                isDone = state.favoriteApps.isNotEmpty(),
                onClick = onOpenFavoritesPicker
            )
            HorizontalDivider(color = MnmlColors.Divider, modifier = Modifier.padding(horizontal = 16.dp))
            SetupActionRow(
                icon = Icons.Rounded.MusicNote,
                title = if (isCz) "Gramofonový přehrávač médií" else "Vinyl media player",
                subtitle = when {
                    state.isMediaListenerEnabled && isCz -> "Aktivní (Přístup k oznámením povolen)"
                    state.isMediaListenerEnabled -> "Active (Notification access granted)"
                    isCz -> "Povol přístup k oznámením pro zobrazení hudby"
                    else -> "Allow Notification access to show playing music"
                },
                isDone = state.isMediaListenerEnabled,
                onClick = onOpenNotificationListenerSettings
            )
            HorizontalDivider(color = MnmlColors.Divider, modifier = Modifier.padding(horizontal = 16.dp))
            SetupActionRow(
                icon = Icons.Rounded.Lock,
                title = if (isCz) "Dvojklik pro zamknutí" else "Double-tap to lock",
                subtitle = when {
                    state.isAccessibilityLockEnabled && isCz -> "Aktivní (Usnadnění zapnuto)"
                    state.isAccessibilityLockEnabled -> "Active (Accessibility enabled)"
                    isCz -> "Povol MNML v Usnadnění (Accessibility)"
                    else -> "Enable MNML in Accessibility settings"
                },
                isDone = state.isAccessibilityLockEnabled,
                onClick = onOpenAccessibilitySettings
            )
        }
    }
}

@Composable
private fun SetupActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDone: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isDone) Color(0x224ADE80) else MnmlColors.ElevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isDone) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (isDone) MnmlColors.BatteryGood else MnmlColors.PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MnmlColors.PureWhite,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                color = if (isDone) MnmlColors.BatteryGood else MnmlColors.MutedWhite,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MnmlColors.MutedWhite,
            modifier = Modifier.size(19.dp)
        )
    }
}
