package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.radio.AudioSpectrumAnalyzer
import com.example.radio.AudioSpectrumFrame
import com.example.radio.RadioPlaybackState
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.isActive

enum class RadioVisualizerTheme(
    val titleCs: String,
    val titleEn: String,
    val accent: Color,
) {
    NOTES("Noty", "Notes", Color(0xFF00E5FF)),
    MATRIX("Tečky & EQ", "Dots & EQ", Color(0xFF3B82F6)),
    BUBBLES("Bubliny", "Bubbles", Color(0xFFA855F7)),
    AURORA("Záře", "Aurora", Color(0xFF22C58B)),
    SPACE("Kosmos", "Space", Color(0xFFFF5A8A));

    fun title(isCs: Boolean): String = if (isCs) titleCs else titleEn
}

enum class RadioVisualizerScheme(
    val index: Int,
    val theme: RadioVisualizerTheme,
    val titleCs: String,
    val titleEn: String,
    val accent: Color,
) {
    // Theme 0: Noty & Melodie (5 schemes)
    MUSICAL_STAFF(0, RadioVisualizerTheme.NOTES, "Notová vlna", "Musical Staff", Color(0xFF00E5FF)),
    GOLDEN_SYMPHONY(1, RadioVisualizerTheme.NOTES, "Zlatá symfonie", "Gold Symphony", Color(0xFFFBBF24)),
    NEON_DUET(2, RadioVisualizerTheme.NOTES, "Neon partitury", "Neon Duet", Color(0xFFFF7EC3)),
    FALLING_NOTES(3, RadioVisualizerTheme.NOTES, "Dešťové noty", "Falling Notes", Color(0xFF34D399)),
    ORBITAL_NOTES(4, RadioVisualizerTheme.NOTES, "Katedrální kruh", "Orbital Clef", Color(0xFF818CF8)),

    // Theme 1: Tečky & EQ (5 schemes)
    DOT_MATRIX(5, RadioVisualizerTheme.MATRIX, "Tečková matice", "Dot Matrix", Color(0xFF00B4FF)),
    CRIMSON_MATRIX(6, RadioVisualizerTheme.MATRIX, "Ohnivá matice", "Fire Matrix", Color(0xFFFF4D6D)),
    RADIAL_MATRIX(7, RadioVisualizerTheme.MATRIX, "Kruhová matice", "Radial Dots", Color(0xFF7CE8FF)),
    NEON_BARS(8, RadioVisualizerTheme.MATRIX, "Klasický EQ", "Neon Bars", Color(0xFFA855F7)),
    MATRIX_CASCADE(9, RadioVisualizerTheme.MATRIX, "LED kaskáda", "LED Cascade", Color(0xFF22C58B)),

    // Theme 2: Bubliny & Voda (5 schemes)
    BUBBLES(10, RadioVisualizerTheme.BUBBLES, "Neon bubliny", "Neon Bubbles", Color(0xFFA855F7)),
    LIQUID_RIPPLES(11, RadioVisualizerTheme.BUBBLES, "Vodní kruhy", "Water Ripples", Color(0xFF06B6D4)),
    LAVA_LAMP(12, RadioVisualizerTheme.BUBBLES, "Lávová lampa", "Lava Lamp", Color(0xFFFF5A8A)),
    CHAMPAGNE_PEARLS(13, RadioVisualizerTheme.BUBBLES, "Šampaňské perly", "Champagne", Color(0xFFFDE68A)),
    JELLYFISH(14, RadioVisualizerTheme.BUBBLES, "Medúzový tanec", "Jellyfish", Color(0xFF34D399)),

    // Theme 3: Záře & Plazma (5 schemes)
    AURORA(15, RadioVisualizerTheme.AURORA, "Aurorální stuhy", "Aurora Silk", Color(0xFF22C58B)),
    PLASMA_FLOW(16, RadioVisualizerTheme.AURORA, "Fotonový proud", "Plasma Flow", Color(0xFFFF5A8A)),
    SOLAR_FLARES(17, RadioVisualizerTheme.AURORA, "Solární erupce", "Solar Flares", Color(0xFFFB923C)),
    EMERALD_MIST(18, RadioVisualizerTheme.AURORA, "Smaragdová mlha", "Emerald Mist", Color(0xFF14B8A6)),
    RAINBOW_HARMONICS(19, RadioVisualizerTheme.AURORA, "Duha & vlny", "Rainbow Wave", Color(0xFFC084FC)),

    // Theme 4: Kosmos & Reaktor (5 schemes)
    RADIAL_REACTOR(20, RadioVisualizerTheme.SPACE, "Kruhový reaktor", "Radial Reactor", Color(0xFF38BDF8)),
    STARFIELD(21, RadioVisualizerTheme.SPACE, "Kosmos & hvězdy", "Warp Stars", Color(0xFF818CF8)),
    QUANTUM_TUNNEL(22, RadioVisualizerTheme.SPACE, "Kvantový tunel", "Quantum Tunnel", Color(0xFF8B5CF6)),
    KALEIDOSCOPE(23, RadioVisualizerTheme.SPACE, "Kaleidoskop", "Kaleidoscope", Color(0xFFFF4D9E)),
    GALAXY_SPIRAL(24, RadioVisualizerTheme.SPACE, "Spirála galaxie", "Galaxy Spiral", Color(0xFF00E5FF));

    fun title(isCs: Boolean): String = if (isCs) titleCs else titleEn

    companion object {
        fun fromIndex(idx: Int): RadioVisualizerScheme =
            entries.getOrElse(idx.coerceIn(0, entries.lastIndex)) { MUSICAL_STAFF }

        fun schemesFor(theme: RadioVisualizerTheme): List<RadioVisualizerScheme> =
            entries.filter { it.theme == theme }
    }
}

/**
 * Fullscreen audio-reactive visualizer for online radio driven by real ExoPlayer PCM FFT analysis.
 * 5 visual themes × 5 distinct schemes each = 25 switchable effects, plus live controls to open
 * the radio station picker or jump straight back to KinoLAN movie even mid-run.
 */
@Composable
fun RadioVisualizerView(
    analyzer: AudioSpectrumAnalyzer,
    radioState: RadioPlaybackState,
    selectedSchemeIndex: Int,
    language: AppLanguage,
    isWorkoutActive: Boolean,
    onSelectScheme: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onOpenRadioPicker: (() -> Unit)? = null,
    onSwitchToMovie: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isCs = language == AppLanguage.CS
    val scheme = RadioVisualizerScheme.fromIndex(selectedSchemeIndex)
    val themeSchemes = remember(scheme.theme) { RadioVisualizerScheme.schemesFor(scheme.theme) }
    var showFullBar by remember { mutableStateOf(!isWorkoutActive) }
    var animTick by remember { mutableIntStateOf(0) }
    var animTime by remember { mutableFloatStateOf(0f) }

    val frame = remember { AudioSpectrumFrame() }
    val stateA = remember { VisualizerStateA() }
    val stateB = remember { VisualizerStateB() }
    val stateExt = remember { VisualizerStateExt() }
    val schemeListState = rememberLazyListState()

    LaunchedEffect(selectedSchemeIndex, showFullBar) {
        if (showFullBar) {
            val localIdx = themeSchemes.indexOfFirst { it.index == selectedSchemeIndex }.coerceAtLeast(0)
            schemeListState.animateScrollToItem(localIdx)
        }
    }

    // 60fps real-time audio-reactive animation loop
    LaunchedEffect(analyzer, radioState.isPlaying) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                animTime += dt
                analyzer.readSmoothed(frame, dt, radioState.isPlaying)
                stateA.step(dt, frame)
                stateB.step(dt, frame)
                stateExt.step(dt, frame)
                animTick++
            }
        }
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }
    val totalSchemes = RadioVisualizerScheme.entries.size

    fun prevScheme() = onSelectScheme((selectedSchemeIndex - 1 + totalSchemes) % totalSchemes)
    fun nextScheme() = onSelectScheme((selectedSchemeIndex + 1) % totalSchemes)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF020612))
            .pointerInput(selectedSchemeIndex) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = {
                        if (dragAccum < -72f) nextScheme()
                        else if (dragAccum > 72f) prevScheme()
                        dragAccum = 0f
                    },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { showFullBar = !showFullBar })
            }
            .testTag("radio_visualizer_root"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            animTick
            when (scheme) {
                // Theme 0: Noty & Melodie
                RadioVisualizerScheme.MUSICAL_STAFF -> drawMusicalStaffScheme(animTime, frame, stateA)
                RadioVisualizerScheme.GOLDEN_SYMPHONY -> drawGoldenSymphonyScheme(animTime, frame, stateA)
                RadioVisualizerScheme.NEON_DUET -> drawNeonDuetsStaffScheme(animTime, frame, stateA, stateExt)
                RadioVisualizerScheme.FALLING_NOTES -> drawFallingNotesRainScheme(animTime, frame, stateA, stateExt)
                RadioVisualizerScheme.ORBITAL_NOTES -> drawOrbitalNotesRingScheme(animTime, frame, stateA)
                // Theme 1: Tečky & EQ
                RadioVisualizerScheme.DOT_MATRIX -> drawDotMatrixWaveScheme(animTime, frame)
                RadioVisualizerScheme.CRIMSON_MATRIX -> drawCrimsonDotMatrixScheme(animTime, frame)
                RadioVisualizerScheme.RADIAL_MATRIX -> drawRadialDotMatrixScheme(animTime, frame)
                RadioVisualizerScheme.NEON_BARS -> drawNeonBarsScheme(frame, stateB)
                RadioVisualizerScheme.MATRIX_CASCADE -> drawMatrixLedCascadeScheme(frame, stateExt)
                // Theme 2: Bubliny & Voda
                RadioVisualizerScheme.BUBBLES -> drawReactiveBubblesScheme(animTime, frame, stateA)
                RadioVisualizerScheme.LIQUID_RIPPLES -> drawLiquidRipplesScheme(animTime, frame, stateB)
                RadioVisualizerScheme.LAVA_LAMP -> drawLavaLampBlobsScheme(animTime, frame)
                RadioVisualizerScheme.CHAMPAGNE_PEARLS -> drawChampagnePearlsScheme(animTime, frame, stateExt)
                RadioVisualizerScheme.JELLYFISH -> drawJellyfishGlowScheme(animTime, frame, stateExt)
                // Theme 3: Záře & Plazma
                RadioVisualizerScheme.AURORA -> drawAuroraRibbonsScheme(animTime, frame, stateA)
                RadioVisualizerScheme.PLASMA_FLOW -> drawPlasmaLissajousScheme(animTime, frame, stateB)
                RadioVisualizerScheme.SOLAR_FLARES -> drawSolarFlaresScheme(animTime, frame, stateExt)
                RadioVisualizerScheme.EMERALD_MIST -> drawEmeraldMistScheme(animTime, frame, stateExt)
                RadioVisualizerScheme.RAINBOW_HARMONICS -> drawRainbowHarmonicsScheme(animTime, frame, stateExt)
                // Theme 4: Kosmos & Reaktor
                RadioVisualizerScheme.RADIAL_REACTOR -> drawRadialReactorScheme(animTime, frame, stateA)
                RadioVisualizerScheme.STARFIELD -> drawWarpStarfieldScheme(animTime, frame, stateB)
                RadioVisualizerScheme.QUANTUM_TUNNEL -> drawQuantumTunnelScheme(animTime, frame, stateB)
                RadioVisualizerScheme.KALEIDOSCOPE -> drawKaleidoscopeScheme(animTime, frame, stateExt)
                RadioVisualizerScheme.GALAXY_SPIRAL -> drawGalaxySpiralScheme(animTime, frame)
            }
        }

        // Compact floating translucent top bar (always keeps Stations, Movie, and Prev/Next accessible!)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Back (outside workout) or Stations + Movie switcher (during workout)
                if (onClose != null && !isWorkoutActive) {
                    VisCircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (isCs) "Zpět" else "Back",
                        onClick = onClose,
                        testTag = "radio_vis_close_btn",
                    )
                } else {
                    if (onOpenRadioPicker != null) {
                        VisPillActionButton(
                            icon = Icons.Rounded.Radio,
                            label = if (isCs) "Stanice" else "Stations",
                            accent = scheme.accent,
                            onClick = onOpenRadioPicker,
                            testTag = "radio_vis_picker_btn",
                        )
                    }
                    if (onSwitchToMovie != null) {
                        VisPillActionButton(
                            icon = Icons.Rounded.Movie,
                            label = if (isCs) "Film" else "Movie",
                            accent = Color(0xFF3B82F6),
                            onClick = onSwitchToMovie,
                            testTag = "radio_vis_movie_btn",
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // Prev / Scheme Pill / Next
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0x8E0A1326),
                        border = BorderStroke(1.dp, scheme.accent.copy(alpha = 0.58f)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = ::prevScheme,
                                modifier = Modifier.testTag("radio_vis_prev_btn"),
                            ) {
                                Icon(
                                    Icons.Rounded.ChevronLeft,
                                    contentDescription = if (isCs) "Předchozí schéma" else "Previous scheme",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clickable { showFullBar = !showFullBar }
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = scheme.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${selectedSchemeIndex + 1}/$totalSchemes • ${scheme.title(isCs)}",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = ::nextScheme,
                                modifier = Modifier.testTag("radio_vis_next_btn"),
                            ) {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = if (isCs) "Další schéma" else "Next scheme",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                // Play/Pause button
                VisCircleIconButton(
                    icon = if (radioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (radioState.isPlaying) "Pauza" else "Přehrát",
                    onClick = onTogglePause,
                    testTag = "radio_vis_play_pause_btn",
                )
            }

            // Expandable 2-row selector: 5 Themes × 5 Schemes each!
            AnimatedVisibility(
                visible = showFullBar,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (radioState.station != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = scheme.accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = listOfNotNull(
                                    radioState.station.name.takeIf { it.isNotBlank() },
                                    radioState.nowPlayingTitle.takeIf { it.isNotBlank() },
                                ).joinToString("  •  "),
                                color = Color(0xFFE0ECFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Row 1: 5 Theme Category Chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(RadioVisualizerTheme.entries) { themeItem ->
                            val isSelectedTheme = themeItem == scheme.theme
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelectedTheme) themeItem.accent.copy(alpha = 0.34f) else Color(0x880B1325),
                                border = BorderStroke(
                                    width = if (isSelectedTheme) 1.5.dp else 1.dp,
                                    color = if (isSelectedTheme) themeItem.accent else Color.White.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .clickable {
                                        val firstInTheme = RadioVisualizerScheme.schemesFor(themeItem).first()
                                        onSelectScheme(firstInTheme.index)
                                    }
                                    .testTag("radio_vis_theme_${themeItem.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(themeItem.accent, CircleShape),
                                    )
                                    Text(
                                        text = themeItem.title(isCs),
                                        color = if (isSelectedTheme) Color.White else Color(0xFFCBD5E1),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelectedTheme) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    // Row 2: 5 Scheme Chips inside the selected Theme
                    LazyRow(
                        state = schemeListState,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(themeSchemes) { localIdx, item ->
                            val selected = item.index == selectedSchemeIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) item.accent.copy(alpha = 0.30f) else Color(0x780B1325),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) item.accent else Color.White.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clickable { onSelectScheme(item.index) }
                                    .testTag("radio_vis_chip_${item.index}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "${localIdx + 1}. ${item.title(isCs)}",
                                        color = if (selected) Color.White else Color(0xFFCBD5E1),
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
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

@Composable
private fun VisCircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color(0x8E0B1325),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun VisPillActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0x8E0B1325),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
