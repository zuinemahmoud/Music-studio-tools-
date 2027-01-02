package com.example.ui.screens.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ArrangeBlock
import com.example.domain.model.ArrangeLaneKind
import com.example.domain.model.ArrangeProjectTrack
import com.example.domain.model.ArrangementSection
import com.example.domain.model.SectionType
import com.example.domain.model.SongSampleClock

internal fun sectionAccentColor(type: SectionType): Color = when (type) {
    SectionType.INTRO -> Color(0xFF5C6BC0)        // Indigo
    SectionType.GROOVE_INTRO -> Color(0xFF26A69A) // Teal (Couplet / Groove)
    SectionType.MAIN -> Color(0xFF43A047)         // Emerald (Couplet / Main)
    SectionType.BUILD_UP -> Color(0xFFFB8C00)     // Amber (Montée)
    SectionType.DROP -> Color(0xFFE91E63)         // Magenta (Refrain / Drop)
    SectionType.BREAKDOWN -> Color(0xFF00ACC1)    // Cyan (Break)
    SectionType.SECOND_DROP -> Color(0xFF8E24AA)  // Violet (Pont / Drop 2)
    SectionType.OUTRO -> Color(0xFF78909C)        // Steel (Outro)
}

internal fun sectionDisplayLabel(sec: ArrangementSection): String {
    val raw = sec.label.trim()
    return when {
        raw.equals("Main Section", true) || raw.equals("Verse", true) -> "Couplet"
        raw.equals("Build-up", true) -> "Montée"
        raw.equals("Drop", true) -> "Refrain / Drop"
        raw.equals("Breakdown", true) -> "Break"
        raw.equals("Second Drop", true) -> "Pont / Drop 2"
        raw.isNotEmpty() -> raw
        else -> when (sec.type) {
            SectionType.INTRO -> "Intro"
            SectionType.GROOVE_INTRO, SectionType.MAIN -> "Couplet"
            SectionType.BUILD_UP -> "Montée"
            SectionType.DROP -> "Refrain / Drop"
            SectionType.BREAKDOWN -> "Break"
            SectionType.SECOND_DROP -> "Pont"
            SectionType.OUTRO -> "Outro"
        }
    }
}

internal fun trackLaneColor(lane: ArrangeLaneKind): Color = when (lane) {
    ArrangeLaneKind.DRUMS -> Color(0xFFEF5350)
    ArrangeLaneKind.PERCUSSIONS -> Color(0xFFFF7043)
    ArrangeLaneKind.SUB_BASS -> Color(0xFF8D6E63)
    ArrangeLaneKind.MAIN_BASS -> Color(0xFFFFA726)
    ArrangeLaneKind.CHORDS -> Color(0xFF66BB6A)
    ArrangeLaneKind.MAIN_MELODY -> Color(0xFF42A5F5)
    ArrangeLaneKind.ARPEGGIATOR -> Color(0xFFAB47BC)
    ArrangeLaneKind.ATMOSPHERIC_PADS -> Color(0xFF26C6DA)
    ArrangeLaneKind.FX -> Color(0xFFEC407A)
    ArrangeLaneKind.VOCAL_AUDIO -> Color(0xFFFFCA28)
}

internal fun formatDurationMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

internal fun computeFitAllDpPerBar(viewportWidthDp: Float, totalBars: Int): Float {
    val safeWidth = viewportWidthDp.coerceAtLeast(160f)
    val safeBars = totalBars.coerceAtLeast(1)
    return (safeWidth / safeBars.toFloat()).coerceIn(3.5f, 96f)
}

internal fun computeVisibleStepRange(
    scrollPx: Float,
    viewportWidthPx: Float,
    pxPerStep: Float,
    totalSteps: Int,
): IntRange {
    if (pxPerStep <= 0f || totalSteps <= 0) return 0..0
    val start = ((scrollPx / pxPerStep).toInt() - 4).coerceAtLeast(0)
    val end = (((scrollPx + viewportWidthPx) / pxPerStep).toInt() + 4).coerceAtMost(totalSteps)
    return start..end.coerceAtLeast(start)
}

internal data class BlockHitResult(
    val block: ArrangeBlock,
    val trackIndex: Int,
    val nearRightEdge: Boolean,
)

internal fun hitTestArrangeBlock(
    tapX: Float,
    tapY: Float,
    scrollOffsetPx: Float,
    pxPerStep: Float,
    rowHeightPx: Float,
    edgeHandleWidthPx: Float,
    tracks: List<ArrangeProjectTrack>,
    blocks: List<ArrangeBlock>,
): BlockHitResult? {
    if (pxPerStep <= 0f || rowHeightPx <= 0f || tracks.isEmpty()) return null
    val trackIndex = (tapY / rowHeightPx).toInt()
    if (trackIndex !in tracks.indices) return null
    val trackId = tracks[trackIndex].id
    // Check in reverse draw order so top/later blocks win if overlapping
    for (i in blocks.indices.reversed()) {
        val blk = blocks[i]
        if (blk.trackId != trackId) continue
        val bx = blk.startStep * pxPerStep - scrollOffsetPx
        val bw = (blk.lengthSteps * pxPerStep).coerceAtLeast(12f)
        if (tapX >= bx - 6f && tapX <= bx + bw + 10f) {
            val rightEdgeStart = (bx + bw - edgeHandleWidthPx).coerceAtLeast(bx + bw * 0.62f)
            val nearRight = tapX >= rightEdgeStart
            return BlockHitResult(block = blk, trackIndex = trackIndex, nearRightEdge = nearRight)
        }
    }
    return null
}

@Composable
internal fun ArrangeurMinimapBar(
    sections: List<ArrangementSection>,
    tracks: List<ArrangeProjectTrack>,
    blocks: List<ArrangeBlock>,
    totalBars: Int,
    timeSignatureNumerator: Int,
    playheadBarFraction: Float,
    loopEnabled: Boolean,
    loopStartBar: Int,
    loopEndBar: Int,
    viewportStartFraction: Float,
    viewportSpanFraction: Float,
    onJumpFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stepsPerBar = SongSampleClock.stepsPerBar(timeSignatureNumerator)
    val totalSteps = (totalBars.coerceAtLeast(1) * stepsPerBar).toFloat()
    val trackIndexMap = tracks.withIndex().associate { it.value.id to it.index }
    val playheadColor = MaterialTheme.colorScheme.tertiary
    val viewportFrameColor = MaterialTheme.colorScheme.onSurface
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val borderCol = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(surfaceBg)
            .border(1.dp, borderCol, RoundedCornerShape(10.dp))
            .testTag("arrange_minimap")
            .pointerInput(totalBars) {
                detectTapGestures { pos ->
                    if (size.width > 0) {
                        onJumpFraction((pos.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(totalBars) {
                detectDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onJumpFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // 1. Colored section strip along top 6.dp
        val stripH = 6.dp.toPx()
        var barCursor = 0
        val safeBars = totalBars.coerceAtLeast(1).toFloat()
        for (i in sections.indices) {
            val sec = sections[i]
            val sx = (barCursor / safeBars) * w
            val sw = (sec.bars / safeBars) * w
            drawRect(
                color = sectionAccentColor(sec.type).copy(alpha = 0.85f),
                topLeft = Offset(sx, 0f),
                size = Size(sw.coerceAtLeast(2f), stripH),
            )
            barCursor += sec.bars
        }

        // 2. Miniature block bars (O(blocks) flat loop, very fast even at 200+ blocks)
        val laneAreaTop = stripH + 2.dp.toPx()
        val laneAreaH = (h - laneAreaTop - 2.dp.toPx()).coerceAtLeast(4f)
        val trackCount = tracks.size.coerceAtLeast(1)
        val laneH = (laneAreaH / trackCount.toFloat()).coerceAtLeast(1.5f)

        for (i in blocks.indices) {
            val blk = blocks[i]
            val tIdx = trackIndexMap[blk.trackId] ?: 0
            val lane = tracks.getOrNull(tIdx)?.laneKind ?: ArrangeLaneKind.MAIN_MELODY
            val bx = (blk.startStep / totalSteps) * w
            val bw = ((blk.lengthSteps / totalSteps) * w).coerceAtLeast(2f)
            val by = laneAreaTop + tIdx * laneH
            val alpha = if (blk.muted) 0.25f else 0.78f
            drawRoundRect(
                color = trackLaneColor(lane).copy(alpha = alpha),
                topLeft = Offset(bx, by),
                size = Size(bw, (laneH - 0.8f).coerceAtLeast(1.2f)),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }

        // 3. Loop zone highlight
        if (loopEnabled && loopEndBar > loopStartBar) {
            val lx = (loopStartBar / safeBars) * w
            val lw = ((loopEndBar - loopStartBar) / safeBars) * w
            drawRect(
                color = Color(0xFF42A5F5).copy(alpha = 0.18f),
                topLeft = Offset(lx, stripH),
                size = Size(lw, h - stripH),
            )
        }

        // 4. Visible viewport indicator box
        val vx = viewportStartFraction.coerceIn(0f, 1f) * w
        val vw = (viewportSpanFraction.coerceIn(0.03f, 1f) * w).coerceAtMost(w - vx + 1f)
        drawRoundRect(
            color = viewportFrameColor.copy(alpha = 0.85f),
            topLeft = Offset(vx, 1f),
            size = Size(vw.coerceAtLeast(8f), h - 2f),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // 5. Playhead needle
        val px = ((playheadBarFraction / safeBars) * w).coerceIn(0f, w)
        drawLine(
            color = playheadColor,
            start = Offset(px, 0f),
            end = Offset(px, h),
            strokeWidth = 2.dp.toPx(),
        )
    }
}
