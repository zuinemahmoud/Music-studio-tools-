package com.example.domain.arrange

import com.example.domain.model.ArrangeBlock
import com.example.domain.model.ArrangeProjectTrack
import com.example.domain.model.ArrangementSection
import com.example.domain.model.MusicProject
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.model.SongSampleClock
import java.util.UUID

data class ArrangeCommandResult(
    val project: MusicProject,
    val undoLabel: String,
)

/**
 * Pure, deterministic executor for [ArrangeCommand].
 * Guarantees:
 * 1. Never mutates or deletes original [MusicProject.patternBanks], [MusicProject.tracks],
 *    or [MusicProject.audioLoopClips].
 * 2. Safe bounds on bars, steps, and loop regions.
 * 3. Identical state transitions for UI interactions and AI actions.
 */
object ArrangeCommandExecutor {

    private fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

    fun apply(inputProject: MusicProject, command: ArrangeCommand): ArrangeCommandResult {
        val base = ProjectSchemaMigrator.migrateToLatest(inputProject)
        val stepsPerBar = SongSampleClock.stepsPerBar(base.timeSignatureNumerator)
        val updated = applySingle(base, command, stepsPerBar)
        val totalBars = updated.totalBars.coerceAtLeast(1)
        val clampedLoopStart = updated.arrangeLoopStartBar.coerceIn(0, (totalBars - 1).coerceAtLeast(0))
        val clampedLoopEnd = updated.arrangeLoopEndBar.coerceIn(clampedLoopStart + 1, totalBars.coerceAtLeast(clampedLoopStart + 1))
        val normalized = updated.copy(
            schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
            arrangeLoopStartBar = clampedLoopStart,
            arrangeLoopEndBar = clampedLoopEnd,
            arrangePlayheadBar = updated.arrangePlayheadBar.coerceIn(0, totalBars),
        )
        return ArrangeCommandResult(project = normalized, undoLabel = command.label)
    }

    private fun applySingle(
        project: MusicProject,
        command: ArrangeCommand,
        stepsPerBar: Int,
    ): MusicProject = when (command) {
        is ArrangeCommand.AddTrack -> {
            val track = ArrangeProjectTrack(
                id = newId("atrk"),
                name = command.name.trim().ifBlank { command.laneKind.displayName },
                laneKind = command.laneKind,
                trackType = command.trackType,
                colorIndex = project.arrangeTracks.size % 10,
            )
            project.copy(arrangeTracks = project.arrangeTracks + track)
        }

        is ArrangeCommand.SetTrackState -> {
            val nextTracks = project.arrangeTracks.map { trk ->
                if (trk.id != command.trackId) trk
                else trk.copy(
                    muted = command.muted ?: trk.muted,
                    solo = command.solo ?: trk.solo,
                    locked = command.locked ?: trk.locked,
                    volume = command.volume?.coerceIn(0f, 1.25f) ?: trk.volume,
                    pan = command.pan?.coerceIn(-1f, 1f) ?: trk.pan,
                )
            }
            project.copy(arrangeTracks = nextTracks)
        }

        is ArrangeCommand.AddBlock -> {
            val targetTrack = project.arrangeTracks.firstOrNull { it.id == command.trackId }
                ?: project.arrangeTracks.firstOrNull()
                ?: return project
            if (targetTrack.locked) return project
            val blk = ArrangeBlock(
                id = newId("blk"),
                trackId = targetTrack.id,
                kind = command.kind,
                label = command.blockLabel.ifBlank { command.kind.name },
                startStep = command.startStep.coerceAtLeast(0),
                lengthSteps = command.lengthSteps.coerceAtLeast(1),
                sourcePatternSlot = command.sourcePatternSlot,
                sourceTrackType = command.sourceTrackType,
                sourceClipId = command.sourceClipId,
                sourceSampleId = command.sourceSampleId,
                inlineNotes = command.inlineNotes,
                inlineDrumSteps = command.inlineDrumSteps,
                linkedGroupId = command.linkedGroupId,
                originalBpm = command.originalBpm,
                colorIndex = command.colorIndex,
            )
            project.copy(arrangeBlocks = (project.arrangeBlocks + blk).sortedBy { it.startStep })
        }

        is ArrangeCommand.MoveBlock -> {
            val targetBlock = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val srcTrack = project.arrangeTracks.firstOrNull { it.id == targetBlock.trackId }
            val dstTrackId = command.targetTrackId ?: targetBlock.trackId
            val dstTrack = project.arrangeTracks.firstOrNull { it.id == dstTrackId }
            if (srcTrack?.locked == true || dstTrack?.locked == true) return project
            val nextBlocks = project.arrangeBlocks.map { blk ->
                if (blk.id != command.blockId) blk
                else blk.copy(
                    trackId = dstTrackId,
                    startStep = command.newStartStep.coerceAtLeast(0),
                )
            }.sortedBy { it.startStep }
            project.copy(arrangeBlocks = nextBlocks)
        }

        is ArrangeCommand.ResizeBlock -> {
            val targetBlock = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val track = project.arrangeTracks.firstOrNull { it.id == targetBlock.trackId }
            if (track?.locked == true) return project
            val nextBlocks = project.arrangeBlocks.map { blk ->
                if (blk.id != command.blockId) blk
                else blk.copy(lengthSteps = command.newLengthSteps.coerceIn(1, 2048))
            }
            project.copy(arrangeBlocks = nextBlocks)
        }

        is ArrangeCommand.DuplicateBlock -> {
            val src = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val track = project.arrangeTracks.firstOrNull { it.id == src.trackId }
            if (track?.locked == true) return project
            val groupId = if (command.linked) (src.linkedGroupId ?: newId("grp")) else null
            val updatedOriginal = if (command.linked && src.linkedGroupId == null) {
                project.arrangeBlocks.map { if (it.id == src.id) it.copy(linkedGroupId = groupId) else it }
            } else {
                project.arrangeBlocks
            }
            val copyStart = (command.targetStartStep ?: src.endStep).coerceAtLeast(0)
            val clone = src.copy(
                id = newId("blk"),
                startStep = copyStart,
                linkedGroupId = groupId,
            )
            project.copy(arrangeBlocks = (updatedOriginal + clone).sortedBy { it.startStep })
        }

        is ArrangeCommand.DeleteBlock -> {
            val target = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val track = project.arrangeTracks.firstOrNull { it.id == target.trackId }
            if (track?.locked == true) return project
            project.copy(arrangeBlocks = project.arrangeBlocks.filterNot { it.id == command.blockId })
        }

        is ArrangeCommand.SplitBlock -> {
            val target = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val track = project.arrangeTracks.firstOrNull { it.id == target.trackId }
            if (track?.locked == true) return project
            val split = command.splitStep
            if (split <= target.startStep || split >= target.endStep) return project
            val leftLen = split - target.startStep
            val rightLen = target.endStep - split
            val leftBlk = target.copy(lengthSteps = leftLen)
            val rightBlk = target.copy(
                id = newId("blk"),
                startStep = split,
                lengthSteps = rightLen,
                offsetSteps = target.offsetSteps + leftLen,
            )
            val nextBlocks = project.arrangeBlocks
                .flatMap { if (it.id == target.id) listOf(leftBlk, rightBlk) else listOf(it) }
                .sortedBy { it.startStep }
            project.copy(arrangeBlocks = nextBlocks)
        }

        is ArrangeCommand.ToggleBlockMute -> {
            project.copy(
                arrangeBlocks = project.arrangeBlocks.map { blk ->
                    if (blk.id == command.blockId) blk.copy(muted = !blk.muted) else blk
                }
            )
        }

        is ArrangeCommand.UnlinkBlock -> {
            val target = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val snapNotes = if (target.inlineNotes.isNotEmpty() || target.sourceTrackType == null) {
                target.inlineNotes
            } else {
                project.tracks.firstOrNull { it.type == target.sourceTrackType }?.notes.orEmpty()
            }
            val snapDrums = if (target.inlineDrumSteps.isNotEmpty() || target.sourcePatternSlot == null) {
                target.inlineDrumSteps
            } else {
                project.patternBanks.firstOrNull { it.slot == target.sourcePatternSlot }?.rows.orEmpty()
            }
            project.copy(
                arrangeBlocks = project.arrangeBlocks.map { blk ->
                    if (blk.id == command.blockId) {
                        blk.copy(
                            linkedGroupId = null,
                            inlineNotes = snapNotes,
                            inlineDrumSteps = snapDrums,
                        )
                    } else blk
                }
            )
        }

        is ArrangeCommand.SetBlockPatternSlot -> {
            val target = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val grp = target.linkedGroupId
            val updateAll = command.applyToAllLinked && grp != null
            project.copy(
                arrangeBlocks = project.arrangeBlocks.map { blk ->
                    val matches = blk.id == target.id || (updateAll && blk.linkedGroupId == grp)
                    if (!matches) blk
                    else {
                        val basePrefix = blk.label.substringBefore(" • Pat ").ifBlank { blk.label }
                        val nextLabel = "$basePrefix • Pat ${command.slot.label}"
                        blk.copy(
                            sourcePatternSlot = command.slot,
                            inlineDrumSteps = emptyList(),
                            linkedGroupId = if (updateAll) grp else if (blk.id == target.id && !command.applyToAllLinked) null else blk.linkedGroupId,
                            label = nextLabel,
                        )
                    }
                }
            )
        }

        is ArrangeCommand.SetBlockInlineNotes -> {
            val target = project.arrangeBlocks.firstOrNull { it.id == command.blockId } ?: return project
            val grp = target.linkedGroupId
            val updateAll = command.applyToAllLinked && grp != null
            project.copy(
                arrangeBlocks = project.arrangeBlocks.map { blk ->
                    val matches = blk.id == target.id || (updateAll && blk.linkedGroupId == grp)
                    if (!matches) blk
                    else blk.copy(
                        inlineNotes = command.notes,
                        linkedGroupId = if (updateAll) grp else if (blk.id == target.id && !command.applyToAllLinked) null else blk.linkedGroupId,
                    )
                }
            )
        }

        is ArrangeCommand.RenameBlock -> {
            val clean = command.newLabel.trim().take(40)
            if (clean.isEmpty()) return project
            project.copy(
                arrangeBlocks = project.arrangeBlocks.map { blk ->
                    if (blk.id == command.blockId) blk.copy(label = clean) else blk
                }
            )
        }

        is ArrangeCommand.AddSection -> {
            val safeBars = command.bars.coerceIn(1, 128)
            val insertAt = (command.insertIndex ?: project.arrangement.size).coerceIn(0, project.arrangement.size)
            val startBar = project.arrangement.take(insertAt).sumOf { it.bars }
            val shiftSteps = safeBars * stepsPerBar
            val thresholdStep = startBar * stepsPerBar
            val newSec = ArrangementSection(
                id = newId("sec"),
                type = command.type,
                label = command.sectionLabel.ifBlank { command.type.label },
                bars = safeBars,
                energy = command.energy.coerceIn(0.05f, 1.0f),
                activeTracks = command.activeTracks.ifEmpty { project.tracks.map { it.type } },
                filterSweep = command.filterSweep,
                colorIndex = project.arrangement.size % 8,
            )
            val nextSections = project.arrangement.toMutableList().apply { add(insertAt, newSec) }
            val shiftedBlocks = if (insertAt < project.arrangement.size) {
                project.arrangeBlocks.map { blk ->
                    if (blk.startStep >= thresholdStep) blk.copy(startStep = blk.startStep + shiftSteps) else blk
                }
            } else {
                project.arrangeBlocks
            }
            project.copy(arrangement = nextSections, arrangeBlocks = shiftedBlocks)
        }

        is ArrangeCommand.RenameSection -> {
            val clean = command.newLabel.trim()
            if (clean.isEmpty()) return project
            project.copy(
                arrangement = project.arrangement.map { sec ->
                    if (sec.id == command.sectionId) sec.copy(label = clean) else sec
                }
            )
        }

        is ArrangeCommand.ResizeSection -> {
            val idx = project.arrangement.indexOfFirst { it.id == command.sectionId }
            if (idx < 0) return project
            val oldSec = project.arrangement[idx]
            val safeBars = command.newBars.coerceIn(1, 128)
            val deltaBars = safeBars - oldSec.bars
            if (deltaBars == 0) return project
            val secStartStep = project.arrangement.take(idx).sumOf { it.bars } * stepsPerBar
            val oldEndStep = secStartStep + oldSec.bars * stepsPerBar
            val deltaSteps = deltaBars * stepsPerBar
            val nextSections = project.arrangement.mapIndexed { i, sec ->
                if (i == idx) sec.copy(bars = safeBars) else sec
            }
            val nextBlocks = if (command.shiftFollowingBlocks) {
                project.arrangeBlocks.map { blk ->
                    when {
                        blk.startStep >= oldEndStep -> {
                            blk.copy(startStep = (blk.startStep + deltaSteps).coerceAtLeast(0))
                        }
                        deltaSteps > 0 && blk.startStep >= secStartStep && blk.endStep == oldEndStep -> {
                            blk.copy(lengthSteps = (blk.lengthSteps + deltaSteps).coerceIn(1, 2048))
                        }
                        else -> blk
                    }
                }
            } else {
                project.arrangeBlocks
            }
            project.copy(arrangement = nextSections, arrangeBlocks = nextBlocks)
        }

        is ArrangeCommand.DoubleSection -> {
            val sec = project.arrangement.firstOrNull { it.id == command.sectionId } ?: return project
            val doubledBars = (sec.bars * 2).coerceIn(1, 128)
            applySingle(
                project,
                ArrangeCommand.ResizeSection(sec.id, doubledBars, shiftFollowingBlocks = true),
                stepsPerBar,
            )
        }

        is ArrangeCommand.DuplicateSection -> {
            val idx = project.arrangement.indexOfFirst { it.id == command.sectionId }
            if (idx < 0) return project
            val src = project.arrangement[idx]
            val secStartBar = project.arrangement.take(idx).sumOf { it.bars }
            val secEndBar = secStartBar + src.bars
            val secStartStep = secStartBar * stepsPerBar
            val secEndStep = secEndBar * stepsPerBar
            val deltaSteps = src.bars * stepsPerBar

            val clonedSec = src.copy(id = newId("sec"), label = "${src.label} (2)")
            val nextSections = project.arrangement.toMutableList().apply { add(idx + 1, clonedSec) }

            val newBlocks = mutableListOf<ArrangeBlock>()
            for (blk in project.arrangeBlocks) {
                when {
                    blk.startStep >= secEndStep -> {
                        newBlocks += blk.copy(startStep = blk.startStep + deltaSteps)
                    }
                    blk.startStep >= secStartStep && blk.startStep < secEndStep -> {
                        newBlocks += blk
                        newBlocks += blk.copy(
                            id = newId("blk"),
                            startStep = blk.startStep + deltaSteps,
                        )
                    }
                    else -> newBlocks += blk
                }
            }
            project.copy(
                arrangement = nextSections,
                arrangeBlocks = newBlocks.sortedBy { it.startStep },
            )
        }

        is ArrangeCommand.DeleteSection -> {
            if (project.arrangement.size <= 1) return project
            val idx = project.arrangement.indexOfFirst { it.id == command.sectionId }
            if (idx < 0) return project
            val target = project.arrangement[idx]
            val secStartStep = project.arrangement.take(idx).sumOf { it.bars } * stepsPerBar
            val secEndStep = secStartStep + target.bars * stepsPerBar
            val deltaSteps = target.bars * stepsPerBar
            val nextSections = project.arrangement.filterNot { it.id == command.sectionId }
            val nextBlocks = project.arrangeBlocks.mapNotNull { blk ->
                when {
                    blk.startStep >= secEndStep -> blk.copy(startStep = (blk.startStep - deltaSteps).coerceAtLeast(0))
                    blk.startStep >= secStartStep -> null
                    else -> blk
                }
            }
            project.copy(arrangement = nextSections, arrangeBlocks = nextBlocks)
        }

        is ArrangeCommand.MoveSection -> {
            val idx = project.arrangement.indexOfFirst { it.id == command.sectionId }
            val targetIdx = (idx + command.direction).coerceIn(0, project.arrangement.lastIndex)
            if (idx < 0 || idx == targetIdx) return project
            val minIdx = minOf(idx, targetIdx)
            val maxIdx = maxOf(idx, targetIdx)
            val rangeStartStep = project.arrangement.take(minIdx).sumOf { it.bars } * stepsPerBar
            val firstSec = project.arrangement[minIdx]
            val secondSec = project.arrangement[maxIdx]
            val midStep = rangeStartStep + firstSec.bars * stepsPerBar
            val rangeEndStep = midStep + secondSec.bars * stepsPerBar
            val firstLen = firstSec.bars * stepsPerBar
            val secondLen = secondSec.bars * stepsPerBar

            val list = project.arrangement.toMutableList()
            val sec = list.removeAt(idx)
            list.add(targetIdx, sec)

            val movedBlocks = project.arrangeBlocks.map { blk ->
                when {
                    blk.startStep in rangeStartStep until midStep -> {
                        blk.copy(startStep = blk.startStep + secondLen)
                    }
                    blk.startStep in midStep until rangeEndStep -> {
                        blk.copy(startStep = (blk.startStep - firstLen).coerceAtLeast(0))
                    }
                    else -> blk
                }
            }.sortedBy { it.startStep }

            project.copy(arrangement = list, arrangeBlocks = movedBlocks)
        }

        is ArrangeCommand.InsertBars -> {
            val safeAdd = command.barCount.coerceIn(1, 128)
            val safeAtBar = command.atBar.coerceIn(0, project.totalBars)
            val thresholdStep = safeAtBar * stepsPerBar
            val shiftSteps = safeAdd * stepsPerBar

            var cursor = 0
            var expanded = false
            val nextSections = project.arrangement.map { sec ->
                val secEnd = cursor + sec.bars
                val out = if (!expanded && safeAtBar in cursor..secEnd) {
                    expanded = true
                    sec.copy(bars = (sec.bars + safeAdd).coerceIn(1, 256))
                } else {
                    sec
                }
                cursor = secEnd
                out
            }
            val nextBlocks = project.arrangeBlocks.map { blk ->
                if (blk.startStep >= thresholdStep) {
                    blk.copy(startStep = blk.startStep + shiftSteps)
                } else {
                    blk
                }
            }
            project.copy(arrangement = nextSections, arrangeBlocks = nextBlocks)
        }

        is ArrangeCommand.SetLoopZone -> {
            val maxBars = project.totalBars.coerceAtLeast(1)
            val start = command.startBar.coerceIn(0, (maxBars - 1).coerceAtLeast(0))
            val end = command.endBar.coerceIn(start + 1, maxBars.coerceAtLeast(start + 1))
            project.copy(
                arrangeLoopZoneEnabled = command.enabled,
                arrangeLoopStartBar = start,
                arrangeLoopEndBar = end,
            )
        }

        is ArrangeCommand.SetPlaybackMode -> {
            project.copy(arrangePlaybackMode = command.enabled)
        }

        is ArrangeCommand.SetPlayheadBar -> {
            project.copy(arrangePlayheadBar = command.bar.coerceIn(0, project.totalBars))
        }

        is ArrangeCommand.Composite -> {
            var current = project
            for (sub in command.commands) {
                current = applySingle(current, sub, stepsPerBar)
            }
            current
        }
    }
}
