package com.example.ui.screens.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.arrange.ArrangeCommand
import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.ArrangeBlock
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ArrangeGridSnap
import com.example.domain.model.MusicProject
import com.example.domain.model.PatternSlot
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.model.SnapMode
import com.example.domain.model.SongSampleClock
import com.example.domain.model.TrackType
import kotlin.math.abs

@Composable
fun ArrangeurTimelineSection(
    project: MusicProject,
    isPlaying: Boolean,
    playheadSample: Long,
    playheadBar: Int,
    crashRecoveryNotice: String?,
    onDismissCrashRecovery: () -> Unit,
    onStartArrangementFromBar: (Int) -> Unit,
    onStopPlayback: () -> Unit,
    onSeekToBar: (Int) -> Unit,
    onSetLoopZone: (Boolean, Int, Int) -> Unit,
    onSetTrackMute: (String, Boolean) -> Unit,
    onSetTrackSolo: (String, Boolean) -> Unit,
    audioBpmWarningMessage: String? = null,
    onDismissAudioBpmWarning: () -> Unit = {},
    onExecuteCommand: (ArrangeCommand) -> Unit = {},
    onOpenBlockInStudio: (ArrangeBlock) -> Unit = {},
    onPlacePatternSlot: (PatternSlot, String?, Int?) -> Unit = { _, _, _ -> },
    onPlaceTrackLoop: (TrackType, String?, Int?) -> Unit = { _, _, _ -> },
    onPlaceAudioClip: (String, String?, Int?) -> Unit = { _, _, _ -> },
    onImportWavMp3Midi: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val safeProject = remember(project) { ProjectSchemaMigrator.migrateToLatest(project) }
    val tracks = safeProject.arrangeTracks
    val blocks = safeProject.arrangeBlocks
    val sections = safeProject.arrangement
    val totalBars = safeProject.totalBars.coerceAtLeast(1)
    val timeSig = safeProject.timeSignatureNumerator.coerceIn(2, 12)
    val stepsPerBar = SongSampleClock.stepsPerBar(timeSig)
    val samplesPerBar = remember(safeProject.bpm, timeSig) {
        SongSampleClock.samplesPerBar(safeProject.bpm, DspAudioEngine.SAMPLE_RATE, timeSig)
    }
    val playheadBarFraction = remember(playheadSample, samplesPerBar, playheadBar) {
        if (samplesPerBar > 0.0) (playheadSample.toDouble() / samplesPerBar).toFloat().coerceIn(0f, totalBars.toFloat())
        else playheadBar.toFloat()
    }

    val density = LocalDensity.current
    var dpPerBar by remember { mutableFloatStateOf(26f) }
    var scrollOffsetPx by remember { mutableFloatStateOf(0f) }
    var viewportWidthPx by remember { mutableFloatStateOf(600f) }
    var followPlayhead by remember { mutableStateOf(true) }
    var snapMode by remember { mutableStateOf(SnapMode.BAR) }
    var contextMenuBlockId by remember { mutableStateOf<String?>(null) }

    // Drag-from-library + on-canvas move/stretch preview state
    val canvasRootPosRef = remember { arrayOf(Offset.Zero) }
    val canvasSizeRef = remember { arrayOf(IntSize.Zero) }
    var activeLibDrag by remember { mutableStateOf<LibraryDragPayload?>(null) }
    var activeLibDragRootPos by remember { mutableStateOf(Offset.Zero) }
    var previewBlockId by remember { mutableStateOf<String?>(null) }
    var previewTrackIndex by remember { mutableStateOf(-1) }
    var previewStartStep by remember { mutableStateOf(0) }
    var previewLengthSteps by remember { mutableStateOf(0) }

    val fitAllDpPerBar = remember(viewportWidthPx, totalBars, density.density) {
        computeFitAllDpPerBar(viewportWidthPx / density.density, totalBars)
    }
    val pxPerBar = with(density) { dpPerBar.dp.toPx() }.coerceAtLeast(3.5f)
    val pxPerStep = pxPerBar / stepsPerBar.toFloat()
    val totalContentWidthPx = (totalBars * pxPerBar).coerceAtLeast(viewportWidthPx)
    val maxScrollPx = (totalContentWidthPx - viewportWidthPx).coerceAtLeast(0f)

    // Keep scroll clamped when zooming or resizing
    LaunchedEffect(maxScrollPx) {
        scrollOffsetPx = scrollOffsetPx.coerceIn(0f, maxScrollPx)
    }

    // Auto-follow live playhead cleanly when playing
    LaunchedEffect(playheadSample, isPlaying, followPlayhead, pxPerBar, viewportWidthPx) {
        if (isPlaying && followPlayhead && viewportWidthPx > 40f) {
            val phX = playheadBarFraction * pxPerBar
            if (phX > scrollOffsetPx + viewportWidthPx * 0.80f || phX < scrollOffsetPx) {
                scrollOffsetPx = (phX - viewportWidthPx * 0.22f).coerceIn(0f, maxScrollPx)
            }
        }
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("arrangeur_timeline_section"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!crashRecoveryNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = "Session récupérée",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = crashRecoveryNotice,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onDismissCrashRecovery,
                            modifier = Modifier.testTag("crash_recovery_dismiss_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fermer l'alerte de récupération",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (!audioBpmWarningMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.testTag("arrange_audio_bpm_warning"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Avertissement tempo audio",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = audioBpmWarningMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onDismissAudioBpmWarning,
                            modifier = Modifier.testTag("arrange_audio_bpm_warning_dismiss"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fermer l'avertissement BPM",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Top summary header: title, total duration, bar & block telemetry
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Arrangeur — Vue globale",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$totalBars mes. • ${formatDurationMmSs(safeProject.durationSeconds)} • ${blocks.size} blocs • ${safeProject.bpm} BPM ${timeSig}/4",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("arrange_total_duration_label"),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "Mes. ${playheadBar + 1}/$totalBars",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            // Control strip: Play Song, Follow, Loop Zone, Tout voir, Zoom - / +
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = isPlaying && safeProject.arrangePlaybackMode,
                    onClick = {
                        if (isPlaying && safeProject.arrangePlaybackMode) {
                            onStopPlayback()
                        } else {
                            onStartArrangementFromBar(playheadBar)
                        }
                    },
                    leadingIcon = {
                        Icon(
                            if (isPlaying && safeProject.arrangePlaybackMode) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = {
                        Text(if (isPlaying && safeProject.arrangePlaybackMode) "Stop Morceau" else "Lire Morceau")
                    },
                    modifier = Modifier.testTag("arrange_play_song_btn"),
                )

                FilterChip(
                    selected = followPlayhead,
                    onClick = { followPlayhead = !followPlayhead },
                    leadingIcon = {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Suivi") },
                    modifier = Modifier.testTag("arrange_follow_playhead_btn"),
                )

                FilterChip(
                    selected = safeProject.arrangeLoopZoneEnabled,
                    onClick = {
                        onSetLoopZone(
                            !safeProject.arrangeLoopZoneEnabled,
                            safeProject.arrangeLoopStartBar,
                            safeProject.arrangeLoopEndBar,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Loop, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            if (safeProject.arrangeLoopZoneEnabled) {
                                "Boucle ${safeProject.arrangeLoopStartBar + 1}-${safeProject.arrangeLoopEndBar}"
                            } else {
                                "Boucle"
                            }
                        )
                    },
                    modifier = Modifier.testTag("arrange_loop_zone_btn"),
                )

                FilterChip(
                    selected = abs(dpPerBar - fitAllDpPerBar) < 0.8f,
                    onClick = {
                        dpPerBar = fitAllDpPerBar
                        scrollOffsetPx = 0f
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.FitScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Tout voir") },
                    modifier = Modifier.testTag("arrange_fit_all_btn"),
                )

                IconButton(
                    onClick = {
                        dpPerBar = (dpPerBar * 0.72f).coerceIn(fitAllDpPerBar.coerceAtMost(3.5f), 110f)
                    },
                    modifier = Modifier.testTag("arrange_zoom_out_btn"),
                ) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = "Dézoomer la ligne de temps")
                }

                IconButton(
                    onClick = {
                        dpPerBar = (dpPerBar * 1.38f).coerceIn(3.5f, 110f)
                    },
                    modifier = Modifier.testTag("arrange_zoom_in_btn"),
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoomer la ligne de temps")
                }

                FilterChip(
                    selected = snapMode != SnapMode.OFF,
                    onClick = {
                        snapMode = when (snapMode) {
                            SnapMode.BAR -> SnapMode.BEAT
                            SnapMode.BEAT -> SnapMode.OFF
                            SnapMode.OFF -> SnapMode.BAR
                        }
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Aimant: ${snapMode.labelFr}") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("arrange_snap_chip"),
                )
            }

            // Full-song interactive mini-map
            ArrangeurMinimapBar(
                sections = sections,
                tracks = tracks,
                blocks = blocks,
                totalBars = totalBars,
                timeSignatureNumerator = timeSig,
                playheadBarFraction = playheadBarFraction,
                loopEnabled = safeProject.arrangeLoopZoneEnabled,
                loopStartBar = safeProject.arrangeLoopStartBar,
                loopEndBar = safeProject.arrangeLoopEndBar,
                viewportStartFraction = (scrollOffsetPx / totalContentWidthPx).coerceIn(0f, 1f),
                viewportSpanFraction = (viewportWidthPx / totalContentWidthPx).coerceIn(0.03f, 1f),
                onJumpFraction = { frac ->
                    val targetBar = (frac * totalBars).toInt().coerceIn(0, (totalBars - 1).coerceAtLeast(0))
                    val targetX = (frac * totalContentWidthPx - viewportWidthPx * 0.3f).coerceIn(0f, maxScrollPx)
                    scrollOffsetPx = targetX
                    onSeekToBar(targetBar)
                },
            )

            // Main Adaptive Portrait / Landscape Multi-Track Canvas
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp
                val headerColWidth = if (isWide) 144.dp else 104.dp
                val rowHeight = if (isWide) 40.dp else 36.dp
                val sectionHeaderHeight = 26.dp
                val rulerHeight = 24.dp
                val topHeaderTotal = sectionHeaderHeight + rulerHeight
                val maxTimelineBodyHeight = if (isWide) 220.dp else 240.dp
                val vScrollState = rememberScrollState()

                val textMeasurer = rememberTextMeasurer()
                val labelStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Color.White)
                val rulerTextStyle = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                val beatLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                val stripeColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.38f)
                val playheadColor = MaterialTheme.colorScheme.tertiary
                val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest

                val trackIndexMap = remember(tracks) {
                    tracks.withIndex().associate { it.value.id to it.index }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxTimelineBodyHeight + topHeaderTotal)
                        .clip(RoundedCornerShape(12.dp))
                        .background(surfaceBg)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                ) {
                    // Left fixed track header column
                    Column(modifier = Modifier.width(headerColWidth)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(topHeaderTotal)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "Pistes (${tracks.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(vScrollState),
                        ) {
                            tracks.forEachIndexed { idx, trk ->
                                val accent = trackLaneColor(trk.laneKind)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight)
                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                        .padding(start = 4.dp, end = 2.dp)
                                        .testTag("arrange_track_row_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(rowHeight - 10.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(accent),
                                    )
                                    Text(
                                        text = if (isWide) trk.name else trk.laneKind.shortName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    // Mute button with accessible 48.dp touch target
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (trk.muted) Color(0xFFD32F2F) else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .clickable { onSetTrackMute(trk.id, !trk.muted) }
                                            .testTag("arrange_track_mute_$idx"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "M",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (trk.muted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (trk.solo) Color(0xFFF9A825) else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .clickable { onSetTrackSolo(trk.id, !trk.solo) }
                                            .testTag("arrange_track_solo_$idx"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "S",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (trk.solo) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right scrollable + 2-finger pinch-zoomable canvas viewport
                    val tracksTotalHeight = rowHeight * tracks.size.coerceAtLeast(1)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .onSizeChanged { viewportWidthPx = it.width.toFloat().coerceAtLeast(100f) }
                            .pointerInput(totalBars, fitAllDpPerBar) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var wasPinching = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.count { it.pressed }
                                        if (pressed == 0) break

                                        if (pressed >= 2) {
                                            wasPinching = true
                                            val zoom = event.calculateZoom()
                                            if (abs(zoom - 1f) > 0.004f) {
                                                val centroid = event.calculateCentroid(useCurrent = true)
                                                val oldPxPerBar = with(density) { dpPerBar.dp.toPx() }.coerceAtLeast(3.5f)
                                                val focusBar = (scrollOffsetPx + centroid.x) / oldPxPerBar
                                                val nextDpPerBar = (dpPerBar * zoom).coerceIn(fitAllDpPerBar.coerceAtMost(3.5f), 110f)
                                                dpPerBar = nextDpPerBar
                                                val newPxPerBar = with(density) { nextDpPerBar.dp.toPx() }.coerceAtLeast(3.5f)
                                                val newTotalW = (totalBars * newPxPerBar).coerceAtLeast(viewportWidthPx)
                                                val newMaxScroll = (newTotalW - viewportWidthPx).coerceAtLeast(0f)
                                                scrollOffsetPx = (focusBar * newPxPerBar - centroid.x).coerceIn(0f, newMaxScroll)
                                            }
                                            event.changes.forEach { it.consume() }
                                        } else if (!wasPinching && pressed == 1) {
                                            val ch = event.changes.first()
                                            val delta = ch.position - ch.previousPosition
                                            if (abs(delta.x) > abs(delta.y) && abs(delta.x) > 0.5f) {
                                                scrollOffsetPx = (scrollOffsetPx - delta.x).coerceIn(0f, maxScrollPx)
                                                ch.consume()
                                            } else if (ch.id == down.id && !ch.positionChanged() && !ch.pressed) {
                                                // Released cleanly
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        // Top Header Canvas: Colored Sections + Tap-to-Seek Bar Ruler
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(topHeaderTotal)
                                .pointerInput(pxPerBar, scrollOffsetPx, totalBars) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown()
                                        var moved = false
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            if (abs(c.position.x - down.position.x) > 8f) moved = true
                                            if (!c.pressed) {
                                                if (!moved) {
                                                    val tappedBar = ((scrollOffsetPx + c.position.x) / pxPerBar)
                                                        .toInt()
                                                        .coerceIn(0, (totalBars - 1).coerceAtLeast(0))
                                                    onSeekToBar(tappedBar)
                                                }
                                                break
                                            }
                                        }
                                    }
                                },
                        ) {
                            val secH = sectionHeaderHeight.toPx()
                            val rulH = rulerHeight.toPx()
                            val w = size.width

                            // 1. Colored sections strip
                            var curBar = 0
                            for (i in sections.indices) {
                                val sec = sections[i]
                                val x0 = curBar * pxPerBar - scrollOffsetPx
                                val sw = sec.bars * pxPerBar
                                curBar += sec.bars
                                if (x0 + sw < 0f || x0 > w) continue
                                val accent = sectionAccentColor(sec.type)
                                val drawX = x0.coerceAtLeast(0f)
                                val drawW = ((x0 + sw).coerceAtMost(w) - drawX).coerceAtLeast(1f)
                                drawRect(
                                    color = accent.copy(alpha = 0.28f),
                                    topLeft = Offset(drawX, 0f),
                                    size = Size(drawW, secH),
                                )
                                drawRect(
                                    color = accent,
                                    topLeft = Offset(drawX, 0f),
                                    size = Size(drawW, 3.dp.toPx()),
                                )
                                if (drawW >= 28.dp.toPx()) {
                                    val title = "${sectionDisplayLabel(sec)} (${sec.bars})"
                                    val measured = textMeasurer.measure(title, labelStyle, maxLines = 1)
                                    if (measured.size.width <= drawW - 6f) {
                                        drawText(
                                            textLayoutResult = measured,
                                            topLeft = Offset(drawX + 4.dp.toPx(), (secH - measured.size.height) * 0.55f),
                                        )
                                    }
                                }
                            }

                            // 2. Measure Ruler & Loop Zone bracket
                            drawRect(
                                color = Color.Black.copy(alpha = 0.14f),
                                topLeft = Offset(0f, secH),
                                size = Size(w, rulH),
                            )
                            if (safeProject.arrangeLoopZoneEnabled) {
                                val lx0 = (safeProject.arrangeLoopStartBar * pxPerBar - scrollOffsetPx).coerceAtLeast(0f)
                                val lx1 = (safeProject.arrangeLoopEndBar * pxPerBar - scrollOffsetPx).coerceAtMost(w)
                                if (lx1 > lx0) {
                                    drawRect(
                                        color = Color(0xFF42A5F5).copy(alpha = 0.30f),
                                        topLeft = Offset(lx0, secH),
                                        size = Size(lx1 - lx0, rulH),
                                    )
                                }
                            }

                            val minBarStep = when {
                                pxPerBar >= 34f -> 1
                                pxPerBar >= 16f -> 2
                                pxPerBar >= 8f -> 4
                                else -> 8
                            }
                            val firstVisBar = (scrollOffsetPx / pxPerBar).toInt().coerceAtLeast(0)
                            val lastVisBar = ((scrollOffsetPx + w) / pxPerBar).toInt().coerceAtMost(totalBars)
                            for (b in firstVisBar..lastVisBar) {
                                val bx = b * pxPerBar - scrollOffsetPx
                                if (bx < -2f || bx > w + 2f) continue
                                val isMajor = (b % minBarStep == 0)
                                drawLine(
                                    color = if (isMajor) gridLineColor else beatLineColor,
                                    start = Offset(bx, if (isMajor) secH else secH + rulH * 0.55f),
                                    end = Offset(bx, secH + rulH),
                                    strokeWidth = if (isMajor) 1.dp.toPx() else 0.5.dp.toPx(),
                                )
                                if (isMajor && b < totalBars) {
                                    val label = textMeasurer.measure("${b + 1}", rulerTextStyle, maxLines = 1)
                                    if (bx + 4f + label.size.width <= w) {
                                        drawText(
                                            textLayoutResult = label,
                                            topLeft = Offset(bx + 3.dp.toPx(), secH + 3.dp.toPx()),
                                        )
                                    }
                                }
                            }

                            // Playhead triangle on ruler
                            val phX = playheadBarFraction * pxPerBar - scrollOffsetPx
                            if (phX in -8f..(w + 8f)) {
                                val tri = Path().apply {
                                    moveTo(phX, secH + rulH)
                                    lineTo(phX - 5.dp.toPx(), secH + rulH - 8.dp.toPx())
                                    lineTo(phX + 5.dp.toPx(), secH + rulH - 8.dp.toPx())
                                    close()
                                }
                                drawPath(tri, color = playheadColor)
                            }
                        }

                        // Culled Tracks + Blocks Canvas (handles 200+ blocks at 60 fps + Lot 3 tap/long-press/move/stretch)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(vScrollState),
                        ) {
                            val edgeHandlePx = with(density) { 14.dp.toPx() }
                            val rowHeightPx = with(density) { rowHeight.toPx() }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(tracksTotalHeight)
                                    .onGloballyPositioned { coords ->
                                        canvasRootPosRef[0] = coords.positionInRoot()
                                        canvasSizeRef[0] = coords.size
                                    }
                                    .pointerInput(blocks, tracks, scrollOffsetPx, pxPerStep, rowHeightPx, snapMode) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val hit = hitTestArrangeBlock(
                                                tapX = down.position.x,
                                                tapY = down.position.y,
                                                scrollOffsetPx = scrollOffsetPx,
                                                pxPerStep = pxPerStep,
                                                rowHeightPx = rowHeightPx,
                                                edgeHandleWidthPx = edgeHandlePx,
                                                tracks = tracks,
                                                blocks = blocks,
                                            )
                                            val touchSlop = viewConfiguration.touchSlop
                                            val longPressMs = viewConfiguration.longPressTimeoutMillis
                                            var mode = 0 // 0 = undecided, 1 = pan/multi, 2 = stretch, 3 = long-move, 4 = long-menu-candidate
                                            var lastPos = down.position

                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                if (ev.changes.count { it.pressed } >= 2) {
                                                    mode = 1
                                                    previewBlockId = null
                                                    break
                                                }
                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                val elapsed = ch.uptimeMillis - down.uptimeMillis
                                                val dist = (ch.position - down.position).getDistance()

                                                if (!ch.pressed) {
                                                    when (mode) {
                                                        0 -> {
                                                            if (hit != null) {
                                                                if (elapsed >= longPressMs) {
                                                                    contextMenuBlockId = hit.block.id
                                                                } else {
                                                                    onOpenBlockInStudio(hit.block)
                                                                }
                                                            }
                                                        }
                                                        2 -> if (previewBlockId != null) {
                                                            onExecuteCommand(
                                                                ArrangeCommand.ResizeBlock(
                                                                    blockId = previewBlockId!!,
                                                                    newLengthSteps = previewLengthSteps,
                                                                )
                                                            )
                                                        }
                                                        3 -> if (previewBlockId != null) {
                                                            val dstTrackId = tracks.getOrNull(previewTrackIndex)?.id
                                                            onExecuteCommand(
                                                                ArrangeCommand.MoveBlock(
                                                                    blockId = previewBlockId!!,
                                                                    targetTrackId = dstTrackId,
                                                                    newStartStep = previewStartStep,
                                                                )
                                                            )
                                                        }
                                                        4 -> if (hit != null) {
                                                            contextMenuBlockId = hit.block.id
                                                        }
                                                    }
                                                    previewBlockId = null
                                                    break
                                                }

                                                if (mode == 0 && hit != null && elapsed >= longPressMs && dist <= touchSlop) {
                                                    mode = 4
                                                    previewBlockId = hit.block.id
                                                    previewTrackIndex = hit.trackIndex
                                                    previewStartStep = hit.block.startStep
                                                    previewLengthSteps = hit.block.lengthSteps
                                                }

                                                if (dist > touchSlop) {
                                                    if (mode == 0) {
                                                        if (hit != null && hit.nearRightEdge) {
                                                            mode = 2
                                                            previewBlockId = hit.block.id
                                                            previewTrackIndex = hit.trackIndex
                                                            previewStartStep = hit.block.startStep
                                                            previewLengthSteps = hit.block.lengthSteps
                                                        } else {
                                                            mode = 1
                                                        }
                                                    } else if (mode == 4 && hit != null) {
                                                        mode = 3
                                                    }
                                                }

                                                when (mode) {
                                                    1 -> {
                                                        val dx = ch.position.x - lastPos.x
                                                        if (abs(dx) > 0.5f) {
                                                            scrollOffsetPx = (scrollOffsetPx - dx).coerceIn(0f, maxScrollPx)
                                                            ch.consume()
                                                        }
                                                    }
                                                    2 -> if (hit != null) {
                                                        val dx = ch.position.x - down.position.x
                                                        val deltaSteps = (dx / pxPerStep).toInt()
                                                        previewLengthSteps = ArrangeGridSnap.snapLengthSteps(
                                                            rawLen = (hit.block.lengthSteps + deltaSteps).coerceAtLeast(1),
                                                            stepsPerBar = stepsPerBar,
                                                            snapMode = snapMode,
                                                        )
                                                        ch.consume()
                                                    }
                                                    3 -> if (hit != null) {
                                                        val dx = ch.position.x - down.position.x
                                                        val deltaSteps = (dx / pxPerStep).toInt()
                                                        previewStartStep = ArrangeGridSnap.snapStep(
                                                            rawStep = (hit.block.startStep + deltaSteps).coerceAtLeast(0),
                                                            stepsPerBar = stepsPerBar,
                                                            snapMode = snapMode,
                                                        )
                                                        previewTrackIndex = (ch.position.y / rowHeightPx).toInt()
                                                            .coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
                                                        ch.consume()
                                                    }
                                                }
                                                lastPos = ch.position
                                            }
                                        }
                                    }
                                    .testTag("arrange_timeline_canvas"),
                            ) {
                                val w = size.width
                                val h = size.height
                                val rowH = rowHeight.toPx()

                                // Alternating bar background & grid lines
                                val firstBar = (scrollOffsetPx / pxPerBar).toInt().coerceAtLeast(0)
                                val lastBar = ((scrollOffsetPx + w) / pxPerBar).toInt().coerceAtMost(totalBars)
                                val drawBeats = pxPerBar >= 44f
                                for (b in firstBar..lastBar) {
                                    val bx = b * pxPerBar - scrollOffsetPx
                                    if (b % 2 == 1 && b < totalBars) {
                                        drawRect(
                                            color = stripeColor,
                                            topLeft = Offset(bx.coerceAtLeast(0f), 0f),
                                            size = Size(pxPerBar.coerceAtMost(w - bx.coerceAtLeast(0f)), h),
                                        )
                                    }
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(bx, 0f),
                                        end = Offset(bx, h),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                    if (drawBeats && b < totalBars) {
                                        val beatPx = pxPerBar / timeSig.toFloat()
                                        for (bt in 1 until timeSig) {
                                            val xBeat = bx + bt * beatPx
                                            if (xBeat in 0f..w) {
                                                drawLine(
                                                    color = beatLineColor,
                                                    start = Offset(xBeat, 0f),
                                                    end = Offset(xBeat, h),
                                                    strokeWidth = 0.6.dp.toPx(),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Track horizontal lanes
                                for (tIdx in 1..tracks.size) {
                                    val y = tIdx * rowH
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(w, y),
                                        strokeWidth = 0.75.dp.toPx(),
                                    )
                                }

                                // Loop zone overlay
                                if (safeProject.arrangeLoopZoneEnabled) {
                                    val lx0 = (safeProject.arrangeLoopStartBar * pxPerBar - scrollOffsetPx).coerceAtLeast(0f)
                                    val lx1 = (safeProject.arrangeLoopEndBar * pxPerBar - scrollOffsetPx).coerceAtMost(w)
                                    if (lx1 > lx0) {
                                        drawRect(
                                            color = Color(0xFF42A5F5).copy(alpha = 0.11f),
                                            topLeft = Offset(lx0, 0f),
                                            size = Size(lx1 - lx0, h),
                                        )
                                    }
                                }

                                // Visible step range culling (prevents drawing off-screen blocks)
                                val visRange = computeVisibleStepRange(
                                    scrollPx = scrollOffsetPx,
                                    viewportWidthPx = w,
                                    pxPerStep = pxPerStep,
                                    totalSteps = totalBars * stepsPerBar,
                                )

                                val padY = 3.dp.toPx()
                                val rad = 5.dp.toPx()
                                val minLabelW = 34.dp.toPx()
                                for (i in blocks.indices) {
                                    val blk = blocks[i]
                                    if (blk.endStep < visRange.first || blk.startStep > visRange.last) continue
                                    val tIdx = trackIndexMap[blk.trackId] ?: continue
                                    val lane = tracks[tIdx].laneKind
                                    val color = trackLaneColor(lane)

                                    val bx = blk.startStep * pxPerStep - scrollOffsetPx
                                    val bw = (blk.lengthSteps * pxPerStep).coerceAtLeast(3.dp.toPx())
                                    val by = tIdx * rowH + padY
                                    val bh = (rowH - padY * 2f).coerceAtLeast(6f)
                                    val alpha = if (blk.muted || tracks[tIdx].muted) 0.25f else 0.78f

                                    drawRoundRect(
                                        color = color.copy(alpha = alpha),
                                        topLeft = Offset(bx, by),
                                        size = Size(bw, bh),
                                        cornerRadius = CornerRadius(rad, rad),
                                    )
                                    drawRoundRect(
                                        color = color.copy(alpha = 0.95f),
                                        topLeft = Offset(bx, by),
                                        size = Size(bw, bh),
                                        cornerRadius = CornerRadius(rad, rad),
                                        style = Stroke(width = 1.dp.toPx()),
                                    )

                                    // Mini visual signature (Audio waveform / MIDI notes / Pattern steps)
                                    if (bw >= 18.dp.toPx() && !blk.muted) {
                                        val innerTop = by + bh * 0.62f
                                        val innerH = bh * 0.28f
                                        when (blk.kind) {
                                            ArrangeBlockKind.AUDIO -> {
                                                val barsCount = (bw / 5.dp.toPx()).toInt().coerceIn(3, 18)
                                                val stepW = (bw - 6.dp.toPx()) / barsCount.toFloat()
                                                for (k in 0 until barsCount) {
                                                    val ampFrac = if (k % 2 == 0) 0.9f else 0.45f
                                                    val wx = bx + 3.dp.toPx() + k * stepW
                                                    drawLine(
                                                        color = Color.White.copy(alpha = 0.65f),
                                                        start = Offset(wx, innerTop + innerH * (1f - ampFrac) * 0.5f),
                                                        end = Offset(wx, innerTop + innerH * (0.5f + ampFrac * 0.5f)),
                                                        strokeWidth = 1.5.dp.toPx(),
                                                    )
                                                }
                                            }
                                            ArrangeBlockKind.MIDI -> {
                                                val noteBars = 4
                                                val segW = (bw - 8.dp.toPx()) / noteBars
                                                for (k in 0 until noteBars) {
                                                    val ny = innerTop + ((k % 3) * 0.25f) * innerH
                                                    drawLine(
                                                        color = Color.White.copy(alpha = 0.7f),
                                                        start = Offset(bx + 4.dp.toPx() + k * segW, ny),
                                                        end = Offset(bx + 4.dp.toPx() + (k + 0.75f) * segW, ny),
                                                        strokeWidth = 2.dp.toPx(),
                                                    )
                                                }
                                            }
                                            ArrangeBlockKind.PATTERN -> {
                                                val dots = (bw / 8.dp.toPx()).toInt().coerceIn(2, 12)
                                                val segW = (bw - 6.dp.toPx()) / dots
                                                for (k in 0 until dots) {
                                                    drawCircle(
                                                        color = Color.White.copy(alpha = if (k % 2 == 0) 0.75f else 0.35f),
                                                        radius = 1.3.dp.toPx(),
                                                        center = Offset(bx + 3.dp.toPx() + k * segW, innerTop + innerH * 0.5f),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Right-edge stretch grip indicator
                                    if (bw >= 20.dp.toPx()) {
                                        val gripX = bx + bw - 3.5.dp.toPx()
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.72f),
                                            start = Offset(gripX, by + 4.dp.toPx()),
                                            end = Offset(gripX, by + bh - 4.dp.toPx()),
                                            strokeWidth = 1.6.dp.toPx(),
                                        )
                                    }

                                    // Linked dot + label if wide enough
                                    if (blk.linkedGroupId != null && bw >= 14.dp.toPx()) {
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.9f),
                                            radius = 2.2.dp.toPx(),
                                            center = Offset(bx + bw - 7.dp.toPx(), by + 5.dp.toPx()),
                                        )
                                    }

                                    if (bw >= minLabelW && bx + 6f < w) {
                                        val measured = textMeasurer.measure(blk.label, labelStyle, maxLines = 1)
                                        val avail = (bw - 10.dp.toPx()).coerceAtLeast(0f)
                                        if (measured.size.width <= avail) {
                                            drawText(
                                                textLayoutResult = measured,
                                                topLeft = Offset(bx + 4.dp.toPx(), by + 2.dp.toPx()),
                                            )
                                        }
                                    }
                                }

                                // Live Move / Stretch ghost preview
                                if (previewBlockId != null && previewTrackIndex in tracks.indices) {
                                    val px = previewStartStep * pxPerStep - scrollOffsetPx
                                    val pw = (previewLengthSteps * pxPerStep).coerceAtLeast(6.dp.toPx())
                                    val py = previewTrackIndex * rowH + padY
                                    val ph = (rowH - padY * 2f).coerceAtLeast(6f)
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.25f),
                                        topLeft = Offset(px, py),
                                        size = Size(pw, ph),
                                        cornerRadius = CornerRadius(rad, rad),
                                    )
                                    drawRoundRect(
                                        color = Color.White,
                                        topLeft = Offset(px, py),
                                        size = Size(pw, ph),
                                        cornerRadius = CornerRadius(rad, rad),
                                        style = Stroke(
                                            width = 2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f),
                                        ),
                                    )
                                }

                                // Library Drag-over drop highlight
                                if (activeLibDrag != null && canvasSizeRef[0].width > 0) {
                                    val local = activeLibDragRootPos - canvasRootPosRef[0]
                                    if (local.x in 0f..canvasSizeRef[0].width.toFloat() && local.y in 0f..canvasSizeRef[0].height.toFloat()) {
                                        val rawStep = ((scrollOffsetPx + local.x) / pxPerStep).toInt().coerceAtLeast(0)
                                        val snappedStep = ArrangeGridSnap.snapStep(rawStep, stepsPerBar, snapMode)
                                        val tIdx = (local.y / rowH).toInt().coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
                                        val gx = snappedStep * pxPerStep - scrollOffsetPx
                                        val gw = (stepsPerBar * 4 * pxPerStep).coerceAtLeast(16.dp.toPx())
                                        val gy = tIdx * rowH + padY
                                        val gh = (rowH - padY * 2f).coerceAtLeast(6f)
                                        drawRoundRect(
                                            color = playheadColor.copy(alpha = 0.28f),
                                            topLeft = Offset(gx, gy),
                                            size = Size(gw, gh),
                                            cornerRadius = CornerRadius(rad, rad),
                                        )
                                        drawRoundRect(
                                            color = playheadColor,
                                            topLeft = Offset(gx, gy),
                                            size = Size(gw, gh),
                                            cornerRadius = CornerRadius(rad, rad),
                                            style = Stroke(width = 2.dp.toPx()),
                                        )
                                    }
                                }

                                // Live playhead needle spanning all track rows
                                val phX = playheadBarFraction * pxPerBar - scrollOffsetPx
                                if (phX in -2f..(w + 2f)) {
                                    drawLine(
                                        color = playheadColor,
                                        start = Offset(phX, 0f),
                                        end = Offset(phX, h),
                                        strokeWidth = 2.dp.toPx(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ArrangeurProjectLibraryBar(
                project = safeProject,
                onPlacePatternSlot = { slot -> onPlacePatternSlot(slot, null, playheadBar) },
                onPlaceTrackLoop = { tType -> onPlaceTrackLoop(tType, null, playheadBar) },
                onPlaceAudioClip = { clipId -> onPlaceAudioClip(clipId, null, playheadBar) },
                onImportWavMp3Midi = onImportWavMp3Midi,
                onDragStart = { payload, rootOffset ->
                    activeLibDrag = payload
                    activeLibDragRootPos = rootOffset
                },
                onDragMove = { rootOffset ->
                    activeLibDragRootPos = rootOffset
                },
                onDragEnd = { cancelOffset ->
                    val payload = activeLibDrag
                    activeLibDrag = null
                    if (payload != null && cancelOffset.x >= 0f && canvasSizeRef[0].width > 0 && canvasSizeRef[0].height > 0) {
                        val local = activeLibDragRootPos - canvasRootPosRef[0]
                        if (local.x in 0f..canvasSizeRef[0].width.toFloat() && local.y in 0f..canvasSizeRef[0].height.toFloat()) {
                            val rawStep = ((scrollOffsetPx + local.x) / pxPerStep).toInt().coerceAtLeast(0)
                            val snappedStep = ArrangeGridSnap.snapStep(rawStep, stepsPerBar, snapMode)
                            val dropBar = (snappedStep / stepsPerBar).coerceAtLeast(0)
                            val rowPxEst = canvasSizeRef[0].height.toFloat() / tracks.size.coerceAtLeast(1)
                            val trkIdx = (local.y / rowPxEst).toInt().coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
                            val targetTrackId = tracks.getOrNull(trkIdx)?.id
                            when (payload) {
                                is LibraryDragPayload.Pattern -> onPlacePatternSlot(payload.slot, targetTrackId, dropBar)
                                is LibraryDragPayload.TrackLoop -> onPlaceTrackLoop(payload.trackType, targetTrackId, dropBar)
                                is LibraryDragPayload.AudioClip -> onPlaceAudioClip(payload.clipId, targetTrackId, dropBar)
                            }
                        }
                    }
                },
            )
        }
    }

    val menuBlock = remember(contextMenuBlockId, blocks) {
        contextMenuBlockId?.let { id -> blocks.firstOrNull { it.id == id } }
    }
    if (menuBlock != null) {
        ArrangeBlockContextMenuDialog(
            block = menuBlock,
            stepsPerBar = stepsPerBar,
            snapMode = snapMode,
            playheadBar = playheadBar,
            onDismiss = { contextMenuBlockId = null },
            onOpenInStudio = { onOpenBlockInStudio(menuBlock) },
            onMoveSteps = { newStep ->
                onExecuteCommand(ArrangeCommand.MoveBlock(blockId = menuBlock.id, newStartStep = newStep))
            },
            onResizeSteps = { newLen ->
                onExecuteCommand(ArrangeCommand.ResizeBlock(blockId = menuBlock.id, newLengthSteps = newLen))
            },
            onSplitAtStep = { splitStep ->
                onExecuteCommand(ArrangeCommand.SplitBlock(blockId = menuBlock.id, splitStep = splitStep))
            },
            onDuplicateLinked = {
                onExecuteCommand(ArrangeCommand.DuplicateBlock(blockId = menuBlock.id, linked = true))
            },
            onDuplicateIndependent = {
                onExecuteCommand(ArrangeCommand.DuplicateBlock(blockId = menuBlock.id, linked = false))
            },
            onUnlinkBlock = {
                onExecuteCommand(ArrangeCommand.UnlinkBlock(blockId = menuBlock.id))
            },
            onSetPatternSlot = { slot, everywhere ->
                onExecuteCommand(
                    ArrangeCommand.SetBlockPatternSlot(
                        blockId = menuBlock.id,
                        slot = slot,
                        applyToAllLinked = everywhere,
                    )
                )
            },
            onToggleMute = {
                onExecuteCommand(ArrangeCommand.ToggleBlockMute(blockId = menuBlock.id))
            },
            onDelete = {
                onExecuteCommand(ArrangeCommand.DeleteBlock(blockId = menuBlock.id))
            },
        )
    }
}
