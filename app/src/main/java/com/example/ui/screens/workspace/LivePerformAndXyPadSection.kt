package com.example.ui.screens.workspace

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.MusicProject
import com.example.domain.model.PatternSlot
import com.example.domain.model.TrackModel
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.StatusErrorDark
import com.example.ui.theme.StatusSuccessDark
import com.example.ui.theme.StatusWarningDark
import kotlin.math.exp
import kotlin.math.ln

private const val XY_MIN_HZ = 180f
private const val XY_MAX_HZ = 10500f
private const val XY_MAX_FX = 0.72f

@Composable
fun LivePerformAndXyPadSection(
    project: MusicProject,
    activeChainSlot: PatternSlot,
    isPlaying: Boolean,
    trackPeakLevels: Map<String, Float>,
    onSwitchPatternSlot: (PatternSlot) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onSetLiveXyFx: (active: Boolean, filterCutoffHz: Float, fxThrow: Float) -> Unit,
    onResetLiveXyFx: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val haptics = LocalHapticFeedback.current
    var latchEnabled by remember { mutableStateOf(false) }
    val currentLatch by rememberUpdatedState(latchEnabled)
    var padActive by remember { mutableStateOf(false) }
    var padX by remember { mutableFloatStateOf(0.88f) } // Normalized 0..1 -> LP cutoff
    var padY by remember { mutableFloatStateOf(0.12f) } // Normalized 0..1 -> FX throw (top = high)

    fun mapCutoffHz(normX: Float): Float {
        val logMin = ln(XY_MIN_HZ.toDouble())
        val logMax = ln(XY_MAX_HZ.toDouble())
        return exp(logMin + (logMax - logMin) * normX.coerceIn(0f, 1f)).toFloat()
    }

    fun dispatchPad(active: Boolean, normX: Float, normY: Float) {
        padX = normX.coerceIn(0f, 1f)
        padY = normY.coerceIn(0f, 1f)
        padActive = active
        if (active) {
            onSetLiveXyFx(true, mapCutoffHz(padX), (padY * XY_MAX_FX).coerceIn(0f, XY_MAX_FX))
        } else {
            onResetLiveXyFx()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_perform_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Clip Launcher Pattern Banks A / B / C / D
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (lang == AppLanguage.FR) "Lanceur de scènes (Banks A–D)" else "Clip Launcher (Banks A–D)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (lang == AppLanguage.FR) {
                                    "Basculez entre vos patterns en direct pendant la lecture."
                                } else {
                                    "Launch pattern variations live while playback runs."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPlaying) StatusSuccessDark.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = if (isPlaying) "LIVE" else "STOP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPlaying) StatusSuccessDark else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PatternSlot.entries.forEach { slot ->
                        val isSelected = project.activePatternSlot == slot
                        val isChainPlaying = isPlaying && activeChainSlot == slot
                        val bankSteps = project.patternBanks.firstOrNull { it.slot == slot }?.rows?.sumOf { r -> r.steps.count { it } } ?: 0
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchPatternSlot(slot)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                isChainPlaying -> MaterialTheme.colorScheme.primary
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected || isChainPlaying) 1.5.dp else 1.dp,
                                color = if (isSelected || isChainPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 68.dp)
                                .testTag("live_clip_${slot.label.lowercase()}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = slot.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isChainPlaying -> MaterialTheme.colorScheme.onPrimary
                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = if (bankSteps > 0) "$bankSteps hits" else "Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = when {
                                        isChainPlaying -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // XY Live Touch FX Pad
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("xy_fx_pad_card"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (lang == AppLanguage.FR) "Pad tactile XY (Filtre & FX)" else "XY Touch FX Pad",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "X: ${mapCutoffHz(padX).toInt()} Hz  •  Y: ${(padY * 100).toInt()}% FX",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (padActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = { dispatchPad(false, 0.92f, 0f) },
                        modifier = Modifier.testTag("xy_fx_reset_btn"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (lang == AppLanguage.FR) "Réinit." else "Reset")
                    }
                }

                val primary = MaterialTheme.colorScheme.primary
                val tertiary = MaterialTheme.colorScheme.tertiary
                val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                val bgSurface = MaterialTheme.colorScheme.surfaceContainerLowest

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgSurface)
                        .testTag("xy_fx_pad_canvas")
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val ny = (1f - offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    dispatchPad(true, nx, ny)
                                    tryAwaitRelease()
                                    if (!currentLatch) {
                                        dispatchPad(false, nx, ny)
                                    }
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val ny = (1f - offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    dispatchPad(true, nx, ny)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val ny = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    dispatchPad(true, nx, ny)
                                },
                                onDragEnd = {
                                    if (!currentLatch) dispatchPad(false, padX, padY)
                                },
                                onDragCancel = {
                                    if (!currentLatch) dispatchPad(false, padX, padY)
                                },
                            )
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (padActive) primary else tertiary).copy(alpha = if (padActive) 0.28f else 0.12f),
                                    Color.Transparent,
                                ),
                                center = Offset(padX * w, (1f - padY) * h),
                                radius = w * 0.55f,
                            )
                        )
                        // 4x4 grid
                        for (i in 1..3) {
                            drawLine(gridLine, Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), strokeWidth = 1f)
                            drawLine(gridLine, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
                        }
                        // Crosshair + puck
                        val cx = padX * w
                        val cy = (1f - padY) * h
                        drawLine(primary.copy(alpha = 0.55f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.5f)
                        drawLine(primary.copy(alpha = 0.55f), Offset(0f, cy), Offset(w, cy), strokeWidth = 1.5f)
                        drawCircle(
                            color = primary.copy(alpha = if (padActive) 0.35f else 0.18f),
                            radius = if (padActive) 34f else 24f,
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = if (padActive) primary else tertiary,
                            radius = 13f,
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 5f,
                            center = Offset(cx, cy),
                        )
                        drawRect(
                            color = if (padActive) primary else gridLine,
                            style = Stroke(width = if (padActive) 3f else 1.5f),
                        )
                    }
                    Text(
                        text = if (lang == AppLanguage.FR) "FX ↑" else "FX ↑",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    )
                    Text(
                        text = "LP 180 Hz → 10.5 kHz",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                    )
                }

                // One-tap XY Scene Preset Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !padActive,
                        onClick = {
                            latchEnabled = false
                            dispatchPad(false, 0.94f, 0f)
                        },
                        label = { Text(if (lang == AppLanguage.FR) "Sec" else "Clean") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("xy_preset_clean"),
                    )
                    FilterChip(
                        selected = padActive && padX < 0.45f,
                        onClick = {
                            latchEnabled = true
                            dispatchPad(true, 0.30f, 0.22f)
                        },
                        label = { Text("Sub Filter") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("xy_preset_sub"),
                    )
                    FilterChip(
                        selected = padActive && padY > 0.65f,
                        onClick = {
                            latchEnabled = true
                            dispatchPad(true, 0.68f, 0.82f)
                        },
                        label = { Text("Space Wash") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("xy_preset_wash"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Maintien (Latch)" else "Latch XY Hold",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = latchEnabled,
                        onCheckedChange = { enabled ->
                            latchEnabled = enabled
                            if (!enabled && padActive) {
                                dispatchPad(false, padX, padY)
                            }
                        },
                        modifier = Modifier.testTag("xy_fx_latch_switch"),
                    )
                }
            }
        }

        // Compact Track Mute/Solo/Peak Live Matrix
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (lang == AppLanguage.FR) "Matrice live des pistes (Mute / Solo / Crête)" else "Live Track Matrix (Mute / Solo / Peak)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                project.tracks.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { track ->
                            LiveTrackTile(
                                track = track,
                                peak = if (track.muted) 0f else (trackPeakLevels[track.id] ?: 0f),
                                onToggleMute = { onToggleTrackMute(track.id) },
                                onToggleSolo = { onToggleTrackSolo(track.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTrackTile(
    track: TrackModel,
    peak: Float,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animPeak by animateFloatAsState(
        targetValue = peak.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 80),
        label = "live_tile_peak",
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                track.solo -> StatusWarningDark
                track.muted -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = track.type.displayName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (track.muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            // Peak bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animPeak)
                        .height(6.dp)
                        .background(
                            when {
                                animPeak > 0.88f -> StatusErrorDark
                                animPeak > 0.65f -> StatusWarningDark
                                else -> StatusSuccessDark
                            }
                        ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = track.muted,
                    onClick = onToggleMute,
                    label = { Text("M", fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("live_mute_${track.type.name.lowercase()}"),
                )
                FilterChip(
                    selected = track.solo,
                    onClick = onToggleSolo,
                    label = { Text("S", fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("live_solo_${track.type.name.lowercase()}"),
                )
            }
        }
    }
}
