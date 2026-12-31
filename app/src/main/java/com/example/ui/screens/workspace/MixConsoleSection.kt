package com.example.ui.screens.workspace

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Switch
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Waves
import com.example.data.preferences.AppLanguage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.MixSettings
import com.example.domain.model.TrackModel
import com.example.domain.model.TrackType
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.StatusErrorDark
import com.example.ui.theme.StatusSuccessDark
import com.example.ui.theme.StatusWarningDark
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

@Composable
fun MixConsoleSection(
    tracks: List<TrackModel>,
    trackPeakLevels: Map<String, Float>,
    masterGain: Float,
    masterPeak: Float,
    isClipping: Boolean,
    onVolumeChange: (String, Float) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleSolo: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMasterGainChange: (Float) -> Unit,
    onPanChange: (String, Float) -> Unit = { _, _ -> },
    onEqChange: (String, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(StudioStrings.mixConsoleTitle(lang), style = MaterialTheme.typography.titleMedium)
                        Text(
                            StudioStrings.mixConsoleSubtitle(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                tracks.forEach { track ->
                    val rawPeak = if (track.muted) 0f else (trackPeakLevels[track.id] ?: 0f)
                    ConsoleChannelStrip(
                        label = track.type.displayName,
                        volume = track.volume,
                        peakLevel = rawPeak,
                        pan = track.pan,
                        eqLowDb = track.eqLowDb,
                        eqMidDb = track.eqMidDb,
                        eqHighDb = track.eqHighDb,
                        muted = track.muted,
                        solo = track.solo,
                        locked = track.locked,
                        isMaster = false,
                        isClipping = false,
                        onVolumeChange = { onVolumeChange(track.id, it) },
                        onPanChange = { onPanChange(track.id, it) },
                        onEqChange = { low, mid, high -> onEqChange(track.id, low, mid, high) },
                        onToggleMute = { onToggleMute(track.id) },
                        onToggleSolo = { onToggleSolo(track.id) },
                        onToggleLock = { onToggleLock(track.id) },
                        testTagPrefix = "console_${track.type.name.lowercase()}",
                    )
                }
                // Master Strip
                ConsoleChannelStrip(
                    label = StudioStrings.masterLabel(lang),
                    volume = (masterGain / 1.5f).coerceIn(0f, 1f),
                    peakLevel = masterPeak.coerceIn(0f, 1f),
                    pan = 0f,
                    eqLowDb = 0f,
                    eqMidDb = 0f,
                    eqHighDb = 0f,
                    muted = false,
                    solo = false,
                    locked = false,
                    isMaster = true,
                    isClipping = isClipping,
                    onVolumeChange = { onMasterGainChange((it * 1.5f).coerceIn(0f, 1.5f)) },
                    onPanChange = {},
                    onEqChange = { _, _, _ -> },
                    onToggleMute = {},
                    onToggleSolo = {},
                    onToggleLock = {},
                    testTagPrefix = "console_master",
                )
            }
        }
    }
}

@Composable
private fun ConsoleChannelStrip(
    label: String,
    volume: Float,
    peakLevel: Float,
    pan: Float,
    eqLowDb: Float,
    eqMidDb: Float,
    eqHighDb: Float,
    muted: Boolean,
    solo: Boolean,
    locked: Boolean,
    isMaster: Boolean,
    isClipping: Boolean,
    onVolumeChange: (Float) -> Unit,
    onPanChange: (Float) -> Unit,
    onEqChange: (Float, Float, Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onToggleLock: () -> Unit,
    testTagPrefix: String,
) {
    val lang = LocalAppLanguage.current
    var eqExpanded by remember { mutableStateOf(false) }
    val hasActiveEq = abs(eqLowDb) >= 0.4f || abs(eqMidDb) >= 0.4f || abs(eqHighDb) >= 0.4f
    val animatedPeak by animateFloatAsState(
        targetValue = peakLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "vu_peak",
    )
    val borderColor = when {
        isClipping -> StatusErrorDark
        isMaster -> MaterialTheme.colorScheme.primary
        solo -> MaterialTheme.colorScheme.tertiary
        muted -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val bgColor = if (isMaster) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isMaster) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(if (eqExpanded && !isMaster) 138.dp else 94.dp)
            .testTag(testTagPrefix),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isMaster) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isMaster) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )

            // Pan / Peak readout (tap to reset Pan to Center)
            val panText = when {
                isMaster -> if (isClipping) "CLIP!" else "${(animatedPeak * 100).toInt()}%"
                abs(pan) < 0.04f -> "C"
                pan < 0f -> "L${(-pan * 100).toInt()}"
                else -> "R${(pan * 100).toInt()}"
            }
            if (!isMaster) {
                Surface(
                    onClick = { onPanChange(0f) },
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_pan_reset"),
                ) {
                    Text(
                        text = panText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Slider(
                    value = pan.coerceIn(-1f, 1f),
                    onValueChange = onPanChange,
                    valueRange = -1f..1f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .testTag("${testTagPrefix}_pan"),
                )
            } else {
                Text(
                    text = panText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isClipping) StatusErrorDark else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Vertical VU-Meter + Vertical Fader side by side
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerticalVuMeter(
                    level = animatedPeak,
                    isClipping = isClipping,
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight(0.92f),
                )
                VerticalFaderSlider(
                    value = volume.coerceIn(0f, 1f),
                    onValueChange = onVolumeChange,
                    modifier = Modifier
                        .width(42.dp)
                        .height(136.dp)
                        .testTag("${testTagPrefix}_fader"),
                )
            }

            val pct = if (isMaster) "${(volume * 150).toInt()}%" else "${(volume * 100).toInt()}%"
            Text(
                text = pct,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
            )

            if (!isMaster) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StripBadgeButton(
                        text = "M",
                        active = muted,
                        activeColor = StatusErrorDark,
                        onClick = onToggleMute,
                        tag = "${testTagPrefix}_mute",
                    )
                    StripBadgeButton(
                        text = "S",
                        active = solo,
                        activeColor = StatusWarningDark,
                        onClick = onToggleSolo,
                        tag = "${testTagPrefix}_solo",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StripBadgeButton(
                        text = "EQ",
                        active = eqExpanded || hasActiveEq,
                        activeColor = MaterialTheme.colorScheme.primary,
                        onClick = { eqExpanded = !eqExpanded },
                        tag = "${testTagPrefix}_eq_toggle",
                    )
                    IconButton(
                        onClick = onToggleLock,
                        modifier = Modifier.testTag("${testTagPrefix}_lock"),
                    ) {
                        Icon(
                            imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (locked) "Unlock" else "Lock",
                            tint = if (locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (eqExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("${testTagPrefix}_eq_drawer"),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("EQ 3B", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            TextButton(
                                onClick = { onEqChange(0f, 0f, 0f) },
                                modifier = Modifier.testTag("${testTagPrefix}_eq_reset"),
                            ) {
                                Text(StudioStrings.reset(lang), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text("L ${eqLowDb.toInt()}dB", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = eqLowDb.coerceIn(-12f, 12f),
                            onValueChange = { onEqChange(it, eqMidDb, eqHighDb) },
                            valueRange = -12f..12f,
                            modifier = Modifier.height(22.dp).testTag("${testTagPrefix}_eq_low"),
                        )
                        Text("M ${eqMidDb.toInt()}dB", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = eqMidDb.coerceIn(-12f, 12f),
                            onValueChange = { onEqChange(eqLowDb, it, eqHighDb) },
                            valueRange = -12f..12f,
                            modifier = Modifier.height(22.dp).testTag("${testTagPrefix}_eq_mid"),
                        )
                        Text("H ${eqHighDb.toInt()}dB", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = eqHighDb.coerceIn(-12f, 12f),
                            onValueChange = { onEqChange(eqLowDb, eqMidDb, it) },
                            valueRange = -12f..12f,
                            modifier = Modifier.height(22.dp).testTag("${testTagPrefix}_eq_high"),
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(74.dp))
                Text(
                    text = if (isClipping) "0dB!" else "OK",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isClipping) StatusErrorDark else StatusSuccessDark,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun StripBadgeButton(
    text: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) activeColor else MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 34.dp, height = 28.dp)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.Black else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun VerticalVuMeter(
    level: Float,
    isClipping: Boolean,
    modifier: Modifier = Modifier,
) {
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier = modifier.clip(RoundedCornerShape(6.dp))) {
        val segments = 14
        val gap = 3.dp.toPx()
        val segH = (size.height - gap * (segments - 1)) / segments
        for (i in 0 until segments) {
            val frac = (i + 1).toFloat() / segments
            val y = size.height - (i + 1) * segH - i * gap
            val lit = level >= frac - 0.04f
            val color = when {
                !lit -> trackBg
                i >= 12 || (isClipping && i >= 11) -> StatusErrorDark
                i >= 9 -> StatusWarningDark
                else -> StatusSuccessDark
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, y),
                size = Size(size.width, segH.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(3f, 3f),
            )
        }
    }
}

@Composable
private fun VerticalFaderSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = -90f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        Constraints(
                            minWidth = constraints.minHeight,
                            maxWidth = constraints.maxHeight,
                            minHeight = constraints.minWidth,
                            maxHeight = constraints.maxWidth,
                        )
                    )
                    layout(placeable.height, placeable.width) {
                        placeable.place(
                            x = -(placeable.width - placeable.height) / 2,
                            y = (placeable.width - placeable.height) / 2,
                        )
                    }
                },
        )
    }
}

@Composable
fun MasterEqVisualCard(
    mix: MixSettings,
    onUpdateMasterEq: (lowDb: Float, midDb: Float, highDb: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = primaryColor)
                    Column {
                        Text(StudioStrings.masterEqTitle(lang), style = MaterialTheme.typography.titleMedium)
                        Text(
                            StudioStrings.masterEqDesc(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = { onUpdateMasterEq(0f, 0f, 0f) },
                    modifier = Modifier.testTag("master_eq_reset"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(StudioStrings.reset(lang))
                }
            }

            // Visual EQ Frequency Response Curve Canvas
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    val w = size.width
                    val h = size.height
                    val centerY = h * 0.5f

                    // Subtle grid lines (+6 dB, 0 dB, -6 dB)
                    drawLine(gridColor, Offset(0f, centerY), Offset(w, centerY), strokeWidth = 1.5f)
                    drawLine(gridColor.copy(alpha = 0.25f), Offset(0f, h * 0.25f), Offset(w, h * 0.25f), strokeWidth = 1f)
                    drawLine(gridColor.copy(alpha = 0.25f), Offset(0f, h * 0.75f), Offset(w, h * 0.75f), strokeWidth = 1f)

                    // Compute smooth 3-band EQ curve across log-frequency axis (40 Hz .. 11 kHz)
                    val path = Path()
                    val fillPath = Path()
                    val samples = 64
                    val minLog = ln(40.0)
                    val maxLog = ln(11000.0)
                    val lowNorm = (mix.masterEqLowDb / 12f).coerceIn(-1f, 1f)
                    val midNorm = (mix.masterEqMidDb / 12f).coerceIn(-1f, 1f)
                    val highNorm = (mix.masterEqHighDb / 12f).coerceIn(-1f, 1f)

                    for (s in 0..samples) {
                        val t = s.toFloat() / samples
                        val freq = exp(minLog + (maxLog - minLog) * t)
                        val wLow = 1.0 / (1.0 + (freq / 260.0) * (freq / 260.0))
                        val wHigh = 1.0 / (1.0 + (3200.0 / freq) * (3200.0 / freq))
                        val wMid = (1.0 - wLow - wHigh).coerceIn(0.0, 1.0)
                        val dbNorm = (lowNorm * wLow + midNorm * wMid + highNorm * wHigh).toFloat()
                        val x = t * w
                        val y = (centerY - dbNorm * (h * 0.42f)).coerceIn(4f, h - 4f)
                        if (s == 0) {
                            path.moveTo(x, y)
                            fillPath.moveTo(x, centerY)
                            fillPath.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(w, centerY)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.28f), tertiaryColor.copy(alpha = 0.08f)),
                        ),
                    )
                    drawPath(
                        path = path,
                        color = primaryColor,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                    )

                    // Node indicators for Low (260Hz), Mid (~950Hz), High (3.2kHz)
                    val nodes = listOf(
                        0.28f to lowNorm,
                        0.55f to midNorm,
                        0.80f to highNorm,
                    )
                    nodes.forEach { (nx, nDb) ->
                        val cx = nx * w
                        val cy = (centerY - nDb * (h * 0.42f)).coerceIn(6f, h - 6f)
                        drawCircle(primaryColor, radius = 5.5f, center = Offset(cx, cy))
                        drawCircle(Color.White, radius = 2.2f, center = Offset(cx, cy))
                    }
                }
            }

            // Frequency axis labels
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("60 Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("260 Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("1 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("3.2 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("10 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            EqBandSlider(
                label = StudioStrings.eqLow(lang),
                valueDb = mix.masterEqLowDb,
                onChange = { onUpdateMasterEq(it, mix.masterEqMidDb, mix.masterEqHighDb) },
                testTag = "master_eq_low",
            )
            EqBandSlider(
                label = StudioStrings.eqMid(lang),
                valueDb = mix.masterEqMidDb,
                onChange = { onUpdateMasterEq(mix.masterEqLowDb, it, mix.masterEqHighDb) },
                testTag = "master_eq_mid",
            )
            EqBandSlider(
                label = StudioStrings.eqHigh(lang),
                valueDb = mix.masterEqHighDb,
                onChange = { onUpdateMasterEq(mix.masterEqLowDb, mix.masterEqMidDb, it) },
                testTag = "master_eq_high",
            )
        }
    }
}

@Composable
private fun EqBandSlider(
    label: String,
    valueDb: Float,
    onChange: (Float) -> Unit,
    testTag: String,
) {
    val formatted = if (valueDb > 0.05f) "+${"%.1f".format(valueDb)} dB" else "${"%.1f".format(valueDb)} dB"
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                formatted,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (abs(valueDb) > 0.1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = valueDb,
            onValueChange = onChange,
            valueRange = -12f..12f,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
fun BpmStereoDelayCard(
    bpm: Int,
    mix: MixSettings,
    onUpdateDelay: (delayMix: Float, feedback: Float, division: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val divisions = listOf("1/4", "1/8", "1/8D", "1/16")
    val delayMs = DspAudioEngine.delayDivisionToMs(bpm, mix.delayDivision)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(StudioStrings.delayTitle(lang), style = MaterialTheme.typography.titleMedium)
                        Text(
                            StudioStrings.delayDesc(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "$delayMs ms",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                divisions.forEach { div ->
                    FilterChip(
                        selected = mix.delayDivision.equals(div, ignoreCase = true),
                        onClick = { onUpdateDelay(mix.delayMix, mix.delayFeedback, div) },
                        label = { Text(div) },
                        modifier = Modifier.testTag("delay_div_${div.replace("/", "_")}"),
                    )
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.delayMixLabel(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${(mix.delayMix * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.delayMix,
                    onValueChange = { onUpdateDelay(it, mix.delayFeedback, mix.delayDivision) },
                    valueRange = 0f..0.75f,
                    modifier = Modifier.testTag("delay_mix_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.delayFeedbackLabel(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${(mix.delayFeedback * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.delayFeedback,
                    onValueChange = { onUpdateDelay(mix.delayMix, it, mix.delayDivision) },
                    valueRange = 0f..0.80f,
                    modifier = Modifier.testTag("delay_feedback_slider"),
                )
            }
        }
    }
}

@Composable
fun ExtraDspFxCard(
    mix: MixSettings,
    onUpdateExtraFx: (
        bitcrushDepth: Float,
        bitcrushDownsample: Int,
        phaserDepth: Float,
        phaserRateHz: Float,
        tapeWobbleDepth: Float,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("extra_dsp_fx_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Waves, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(StudioStrings.extraFxTitle(lang), style = MaterialTheme.typography.titleMedium)
                        Text(
                            StudioStrings.extraFxDesc(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = { onUpdateExtraFx(0f, 1, 0f, 0.8f, 0f) },
                    modifier = Modifier.testTag("extra_fx_reset"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(StudioStrings.reset(lang))
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.fxBitcrushDepth(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${(mix.bitcrushDepth * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.bitcrushDepth,
                    onValueChange = { onUpdateExtraFx(it, mix.bitcrushDownsample, mix.phaserDepth, mix.phaserRateHz, mix.tapeWobbleDepth) },
                    valueRange = 0f..1f,
                    modifier = Modifier.testTag("fx_bitcrush_depth_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.fxBitcrushRate(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${mix.bitcrushDownsample}×", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.bitcrushDownsample.toFloat(),
                    onValueChange = { onUpdateExtraFx(mix.bitcrushDepth, it.toInt().coerceIn(1, 16), mix.phaserDepth, mix.phaserRateHz, mix.tapeWobbleDepth) },
                    valueRange = 1f..16f,
                    steps = 14,
                    modifier = Modifier.testTag("fx_bitcrush_rate_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.fxPhaserDepth(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${(mix.phaserDepth * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.phaserDepth,
                    onValueChange = { onUpdateExtraFx(mix.bitcrushDepth, mix.bitcrushDownsample, it, mix.phaserRateHz, mix.tapeWobbleDepth) },
                    valueRange = 0f..1f,
                    modifier = Modifier.testTag("fx_phaser_depth_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.fxPhaserRate(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${"%.1f".format(mix.phaserRateHz)} Hz", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.phaserRateHz,
                    onValueChange = { onUpdateExtraFx(mix.bitcrushDepth, mix.bitcrushDownsample, mix.phaserDepth, it, mix.tapeWobbleDepth) },
                    valueRange = 0.1f..6f,
                    modifier = Modifier.testTag("fx_phaser_rate_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(StudioStrings.fxTapeWobble(lang), style = MaterialTheme.typography.bodySmall)
                    Text("${(mix.tapeWobbleDepth * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.tapeWobbleDepth,
                    onValueChange = { onUpdateExtraFx(mix.bitcrushDepth, mix.bitcrushDownsample, mix.phaserDepth, mix.phaserRateHz, it) },
                    valueRange = 0f..1f,
                    modifier = Modifier.testTag("fx_tape_wobble_slider"),
                )
            }
        }
    }
}

@Composable
fun TrackSendAutomationCard(
    tracks: List<TrackModel>,
    onUpdateStep: (TrackType, lane: String, stepIndex: Int, value: Float) -> Unit,
    onApplyPreset: (TrackType, lane: String, presetKey: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    if (tracks.isEmpty()) return
    var selectedTrackType by remember(tracks.first().type) {
        mutableStateOf(tracks.firstOrNull { !it.type.isPercussive }?.type ?: tracks.first().type)
    }
    var selectedLane by remember { mutableStateOf("VOLUME") }
    val selectedTrack = tracks.firstOrNull { it.type == selectedTrackType } ?: tracks.first()

    val maxVal = if (selectedLane == "VOLUME") 1.35f else 1.25f
    val defaultVal = when (selectedLane) {
        "REVERB" -> 0.35f
        "DELAY" -> 0.25f
        else -> 1.0f
    }
    val values = when (selectedLane) {
        "REVERB" -> if (selectedTrack.reverbSendAutomation.size == 16) selectedTrack.reverbSendAutomation else List(16) { defaultVal }
        "DELAY" -> if (selectedTrack.delaySendAutomation.size == 16) selectedTrack.delaySendAutomation else List(16) { defaultVal }
        else -> if (selectedTrack.volumeAutomation.size == 16) selectedTrack.volumeAutomation else List(16) { defaultVal }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("track_send_automation_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = StudioStrings.sendAutoTitle(lang),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            // Track selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tracks.forEach { trk ->
                    FilterChip(
                        selected = trk.type == selectedTrackType,
                        onClick = { selectedTrackType = trk.type },
                        label = { Text(trk.type.displayName) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            // Lane selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "VOLUME" to StudioStrings.laneVolume(lang),
                    "REVERB" to StudioStrings.laneReverb(lang),
                    "DELAY" to StudioStrings.laneDelay(lang),
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedLane == key,
                        onClick = { selectedLane = key },
                        label = { Text(label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("auto_lane_${key.lowercase()}"),
                    )
                }
            }

            // Preset shape buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("RISE", "FALL", "PULSE", "THROW", "DUCK", "RESET").forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyPreset(selectedTrackType, selectedLane, preset) },
                        label = { Text(if (preset == "RESET") StudioStrings.reset(lang) else preset) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            // 16 clickable step bars (tap cycles level cleanly for reliable touch control)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                val levels = listOf(0.10f, 0.35f, 0.65f, 0.95f, maxVal)
                values.forEachIndexed { idx, v ->
                    val frac = (v / maxVal).coerceIn(0.08f, 1f)
                    val barColor = when (selectedLane) {
                        "REVERB" -> MaterialTheme.colorScheme.tertiary
                        "DELAY" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        onClick = {
                            val nextLevel = levels.firstOrNull { it > v + 0.08f } ?: levels.first()
                            onUpdateStep(selectedTrackType, selectedLane, idx, nextLevel)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(40.dp)
                            .height(84.dp)
                            .testTag("auto_step_$idx"),
                    ) {
                        Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(barColor.copy(alpha = 0.85f)),
                            )
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveSpectrumAndStereoMeterCard(
    bands: FloatArray,
    stereoCorrelation: Float,
    lufsEstimate: Float,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val corrClamped = stereoCorrelation.coerceIn(-1f, 1f)
    val corrColor = when {
        corrClamped < 0f -> StatusErrorDark
        corrClamped < 0.35f -> StatusWarningDark
        else -> StatusSuccessDark
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_spectrum_stereo_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = primaryColor)
                    Column {
                        Text(
                            text = if (lang == AppLanguage.FR) "Analyseur FFT & Corrélation stéréo" else "FFT Spectrum & Stereo Meter",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (lang == AppLanguage.FR) "24 bandes temps réel • Phase • LUFS court terme" else "24-band live FFT • Phase • Short-term LUFS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = if (lufsEstimate <= -55f) "-- LUFS" else "${String.format(java.util.Locale.US, "%.1f", lufsEstimate)} LUFS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // 24-band FFT spectrum canvas
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    val count = bands.size.coerceAtLeast(1)
                    val gap = 3.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                    for (i in 0 until count) {
                        val mag = bands[i].coerceIn(0f, 1f)
                        val barH = (size.height * mag).coerceAtLeast(2f)
                        val x = i * (barW + gap)
                        val y = size.height - barH
                        drawRoundRect(
                            color = trackBg.copy(alpha = 0.35f),
                            topLeft = Offset(x, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        val barColor = when {
                            mag > 0.85f -> StatusErrorDark
                            i > count * 0.68f -> tertiaryColor
                            i > count * 0.33f -> secondaryColor
                            else -> primaryColor
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                }
            }

            // Stereo correlation phase meter (-1 .. +1)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Corrélation phase (-1 / 0 / +1)" else "Phase Correlation (-1 / 0 / +1)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "%+.2f".format(corrClamped),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = corrColor,
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(trackBg),
                ) {
                    val midX = size.width * 0.5f
                    val markerX = ((corrClamped + 1f) * 0.5f * size.width).coerceIn(4f, size.width - 4f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.45f),
                        start = Offset(midX, 0f),
                        end = Offset(midX, size.height),
                        strokeWidth = 2f,
                    )
                    val startX = minOf(midX, markerX)
                    val barWidth = abs(markerX - midX).coerceAtLeast(4f)
                    drawRoundRect(
                        color = corrColor,
                        topLeft = Offset(startX, 2f),
                        size = Size(barWidth, (size.height - 4f).coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            }
        }
    }
}

@Composable
fun MasterCompressorLimiterCard(
    mix: MixSettings,
    compGainReductionDb: Float,
    onUpdateCompressor: (
        enabled: Boolean,
        thresholdDb: Float,
        ratio: Float,
        makeupDb: Float,
        limiterCeilingDb: Float,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val grFrac = (abs(compGainReductionDb) / 18f).coerceIn(0f, 1f)
    val grColor = when {
        abs(compGainReductionDb) > 8f -> StatusErrorDark
        abs(compGainReductionDb) > 3f -> StatusWarningDark
        else -> StatusSuccessDark
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("master_comp_limiter_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = if (lang == AppLanguage.FR) "Compresseur Bus & Limiteur Brickwall" else "Master Bus Comp & Brickwall Limiter",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (lang == AppLanguage.FR) {
                                "GR : ${String.format(java.util.Locale.US, "%.1f", compGainReductionDb)} dB"
                            } else {
                                "GR: ${String.format(java.util.Locale.US, "%.1f", compGainReductionDb)} dB"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mix.compEnabled && abs(compGainReductionDb) > 0.2f) grColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = { onUpdateCompressor(false, -14.0f, 3.0f, 2.0f, -0.3f) },
                        modifier = Modifier.testTag("master_comp_reset_btn"),
                    ) {
                        Text(StudioStrings.reset(lang))
                    }
                    Switch(
                        checked = mix.compEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateCompressor(enabled, mix.compThresholdDb, mix.compRatio, mix.compMakeupDb, mix.limiterCeilingDb)
                        },
                        modifier = Modifier.testTag("master_comp_enabled_switch"),
                    )
                }
            }

            // Live GR meter bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (mix.compEnabled) grFrac else 0f)
                        .height(7.dp)
                        .background(grColor),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == AppLanguage.FR) "Seuil (Threshold)" else "Threshold", style = MaterialTheme.typography.bodySmall)
                    Text("${"%.1f".format(mix.compThresholdDb)} dB", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.compThresholdDb,
                    onValueChange = { onUpdateCompressor(mix.compEnabled, it, mix.compRatio, mix.compMakeupDb, mix.limiterCeilingDb) },
                    valueRange = -30f..0f,
                    modifier = Modifier.testTag("comp_threshold_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ratio", style = MaterialTheme.typography.bodySmall)
                    Text("${"%.1f".format(mix.compRatio)}:1", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.compRatio,
                    onValueChange = { onUpdateCompressor(mix.compEnabled, mix.compThresholdDb, it, mix.compMakeupDb, mix.limiterCeilingDb) },
                    valueRange = 1.5f..10f,
                    modifier = Modifier.testTag("comp_ratio_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Makeup Gain", style = MaterialTheme.typography.bodySmall)
                    Text("+${"%.1f".format(mix.compMakeupDb)} dB", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.compMakeupDb,
                    onValueChange = { onUpdateCompressor(mix.compEnabled, mix.compThresholdDb, mix.compRatio, it, mix.limiterCeilingDb) },
                    valueRange = 0f..12f,
                    modifier = Modifier.testTag("comp_makeup_slider"),
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == AppLanguage.FR) "Plafond Limiteur" else "Limiter Ceiling", style = MaterialTheme.typography.bodySmall)
                    Text("${"%.1f".format(mix.limiterCeilingDb)} dBTP", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = mix.limiterCeilingDb,
                    onValueChange = { onUpdateCompressor(mix.compEnabled, mix.compThresholdDb, mix.compRatio, mix.compMakeupDb, it) },
                    valueRange = -3.0f..-0.1f,
                    modifier = Modifier.testTag("limiter_ceiling_slider"),
                )
            }
        }
    }
}


