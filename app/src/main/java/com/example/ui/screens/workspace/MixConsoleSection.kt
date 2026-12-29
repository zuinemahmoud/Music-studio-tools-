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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
                        muted = track.muted,
                        solo = track.solo,
                        locked = track.locked,
                        isMaster = false,
                        isClipping = false,
                        onVolumeChange = { onVolumeChange(track.id, it) },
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
                    muted = false,
                    solo = false,
                    locked = false,
                    isMaster = true,
                    isClipping = isClipping,
                    onVolumeChange = { onMasterGainChange((it * 1.5f).coerceIn(0f, 1.5f)) },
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
    muted: Boolean,
    solo: Boolean,
    locked: Boolean,
    isMaster: Boolean,
    isClipping: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onToggleLock: () -> Unit,
    testTagPrefix: String,
) {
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
            .width(86.dp)
            .testTag(testTagPrefix),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isMaster) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isMaster) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )

            // Pan / Peak readout
            val panText = when {
                isMaster -> if (isClipping) "CLIP!" else "${(animatedPeak * 100).toInt()}%"
                abs(pan) < 0.04f -> "C"
                pan < 0f -> "L${(-pan * 100).toInt()}"
                else -> "R${(pan * 100).toInt()}"
            }
            Text(
                text = panText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isClipping) StatusErrorDark else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Vertical VU-Meter + Vertical Fader side by side
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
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
                        .height(140.dp)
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
            } else {
                Spacer(modifier = Modifier.height(54.dp))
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
