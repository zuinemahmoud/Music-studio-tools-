package com.example.domain.audio

import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.DrumVoice
import com.example.domain.model.FilterType
import com.example.domain.model.MusicProject
import com.example.domain.model.NoteEvent
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.model.SongSampleClock
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

class CompiledNote(
    val midiNote: Int,
    val startStep: Int,
    val durationSteps: Int,
    val velocity: Float,
    val expression: Float,
    val freqHz: Double,
)

class CompiledArrangeTrack(
    val trackTypeOrdinal: Int,
    val muted: Boolean,
    val solo: Boolean,
    val volume: Float,
    val panL: Float,
    val panR: Float,
    val waveformOrdinal: Int,
    val filterTypeOrdinal: Int,
    val baseSvfF: Float,
    val resQ: Float,
    val attackSamples: Int,
    val decaySamples: Int,
    val sustain: Float,
    val releaseSamples: Int,
    val detuneRatio: Double,
    val unison: Int,
    val lfoRateHz: Double,
    val lfoDepth: Double,
    val wavetablePos: Double,
    val fmRatio: Double,
    val fmIndex: Double,
)

class CompiledSection(
    val startStep: Int,
    val endStep: Int,
    val energy: Float,
    val filterSweep: Boolean,
    val activeTrackMask: Int,
)

class CompiledDrumRow(
    val voiceOrdinal: Int,
    val isPercGroup: Boolean,
    val muted: Boolean,
    val solo: Boolean,
    val stepCount: Int,
    val active: BooleanArray,
    val velocity: FloatArray,
    val probability: IntArray,
    val ratchet: IntArray,
    val flam: BooleanArray,
    val accent: BooleanArray,
    val panL: FloatArray,
    val panR: FloatArray,
    val customPcm: ShortArray?,
    val customSampleRate: Int,
)

class CompiledBlock(
    val trackIndex: Int,
    val kindOrdinal: Int,
    val startStep: Int,
    val endStep: Int,
    val offsetSteps: Int,
    val patternSteps: Int,
    val slotOrdinal: Int,
    val sourceTrackOrdinal: Int,
    val gain: Float,
    val muted: Boolean,
    val notes: Array<CompiledNote>,
    val customDrumRows: Array<CompiledDrumRow>?,
    val startSample: Long,
    val clipLeft: ShortArray?,
    val clipRight: ShortArray?,
    val clipSampleRate: Int,
    val clipLoopSamples: Long,
)

class CompiledArrangementSnapshot(
    val bpm: Int,
    val sampleRate: Int,
    val timeSignatureNumerator: Int,
    val swing: Float,
    val masterGain: Float,
    val stepsPerBar: Int,
    val totalBars: Int,
    val totalSteps: Int,
    val totalSongSamples: Long,
    val loopEnabled: Boolean,
    val loopStartBar: Int,
    val loopEndBar: Int,
    val loopStartSample: Long,
    val loopEndSample: Long,
    val metronomeEnabled: Boolean,
    val metronomeVolume: Float,
    val randomSeed: Long,
    val hasAnyTrackSolo: Boolean,
    val tracks: Array<CompiledArrangeTrack>,
    val sections: Array<CompiledSection>,
    val blocks: Array<CompiledBlock>,
    val drumBanks: Array<Array<CompiledDrumRow>>,
    val drumRowHasSolo: BooleanArray,
)

object ArrangementSnapshotCompiler {
    fun compile(
        rawProject: MusicProject,
        sampleRate: Int = DspAudioEngine.SAMPLE_RATE,
        metronomeOverride: Boolean = false,
        metronomeVolume: Float = 0.75f,
    ): CompiledArrangementSnapshot {
        val project = ProjectSchemaMigrator.migrateToLatest(rawProject)
        val safeBpm = project.bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        val safeTimeSig = project.timeSignatureNumerator.coerceIn(2, 12)
        val stepsPerBar = SongSampleClock.stepsPerBar(safeTimeSig)
        val totalBars = project.totalBars.coerceAtLeast(1)
        val totalSteps = totalBars * stepsPerBar
        val totalSongSamples = SongSampleClock.barStartSample(totalBars, safeBpm, sampleRate, safeTimeSig)

        val loopStartBar = project.arrangeLoopStartBar.coerceIn(0, (totalBars - 1).coerceAtLeast(0))
        val loopEndBar = project.arrangeLoopEndBar.coerceIn(loopStartBar + 1, totalBars.coerceAtLeast(loopStartBar + 1))
        val loopStartSample = SongSampleClock.barStartSample(loopStartBar, safeBpm, sampleRate, safeTimeSig)
        val loopEndSample = SongSampleClock.barStartSample(loopEndBar, safeBpm, sampleRate, safeTimeSig)

        val hasAnySolo = project.arrangeTracks.any { it.solo } || project.tracks.any { it.solo }
        val trackIdToIndex = HashMap<String, Int>(project.arrangeTracks.size)
        val compiledTracks = Array(project.arrangeTracks.size) { idx ->
            val aTrk = project.arrangeTracks[idx]
            trackIdToIndex[aTrk.id] = idx
            val src = aTrk.trackType?.let { t -> project.tracks.firstOrNull { it.type == t } }
            val preset = src?.preset
            val cutoffHz = (preset?.filterCutoffHz ?: 3200f).coerceIn(80f, sampleRate * 0.42f).toDouble()
            val baseSvfF = (2.0 * sin(PI * cutoffHz / (sampleRate * 2.0))).coerceIn(0.008, 0.85).toFloat()
            val resQ = (1.0f - (preset?.resonance ?: 0.2f).coerceIn(0f, 0.86f) * 0.84f).coerceIn(0.16f, 1.0f)
            val pan = (src?.pan ?: aTrk.pan).coerceIn(-1f, 1f)
            val (pl, pr) = DspAudioEngine.equalPowerGains(pan)
            CompiledArrangeTrack(
                trackTypeOrdinal = aTrk.trackType?.ordinal ?: -1,
                muted = aTrk.muted || (src?.muted == true),
                solo = aTrk.solo || (src?.solo == true),
                volume = (src?.volume ?: aTrk.volume).coerceIn(0f, 1.3f),
                panL = pl,
                panR = pr,
                waveformOrdinal = (preset?.waveform ?: OscillatorWaveform.SAW).ordinal,
                filterTypeOrdinal = (preset?.filterType ?: FilterType.LOW_PASS).ordinal,
                baseSvfF = baseSvfF,
                resQ = resQ,
                attackSamples = ((preset?.attackMs ?: 12).coerceIn(2, 2000) * sampleRate / 1000).coerceAtLeast(8),
                decaySamples = ((preset?.decayMs ?: 180).coerceIn(10, 4000) * sampleRate / 1000).coerceAtLeast(16),
                sustain = (preset?.sustain ?: 0.65f).coerceIn(0.05f, 1.0f),
                releaseSamples = ((preset?.releaseMs ?: 160).coerceIn(20, 4000) * sampleRate / 1000).coerceAtLeast(24),
                detuneRatio = 2.0.pow((preset?.detuneCents ?: 0f).coerceIn(-100f, 100f) / 1200.0),
                unison = (preset?.unisonVoices ?: 1).coerceIn(1, 2),
                lfoRateHz = (preset?.lfoRateHz ?: 0f).coerceIn(0f, 16f).toDouble(),
                lfoDepth = (preset?.lfoDepth ?: 0f).coerceIn(0f, 1f).toDouble(),
                wavetablePos = (preset?.wavetablePos ?: 0f).coerceIn(0f, 1f).toDouble(),
                fmRatio = (preset?.fmRatio ?: 2.0f).coerceIn(0.25f, 8.0f).toDouble(),
                fmIndex = (preset?.fmIndex ?: 0f).coerceIn(0f, 6.0f).toDouble(),
            )
        }

        var secCursorStep = 0
        val compiledSections = Array(project.arrangement.size) { idx ->
            val sec = project.arrangement[idx]
            val start = secCursorStep
            val len = sec.bars.coerceIn(1, 128) * stepsPerBar
            secCursorStep += len
            var mask = 0
            for (t in sec.activeTracks) {
                mask = mask or (1 shl t.ordinal)
            }
            CompiledSection(
                startStep = start,
                endStep = secCursorStep,
                energy = sec.energy.coerceIn(0.05f, 1.0f),
                filterSweep = sec.filterSweep,
                activeTrackMask = mask,
            )
        }

        val slotEntries = PatternSlot.entries
        val drumHasSolo = BooleanArray(slotEntries.size)
        val compiledDrumBanks = Array(slotEntries.size) { slotIdx ->
            val slot = slotEntries[slotIdx]
            val bank = project.patternBanks.firstOrNull { it.slot == slot }
            val fallbackRows = project.tracks.firstOrNull { it.type == TrackType.DRUMS }?.drumRows.orEmpty()
            val rows = bank?.rows ?: fallbackRows
            drumHasSolo[slotIdx] = rows.any { it.solo }
            compileDrumRows(rows, sampleRate)
        }

        val trackNotesPool = Array(TrackType.entries.size) { tIdx ->
            val tType = TrackType.entries[tIdx]
            val trk = project.tracks.firstOrNull { it.type == tType }
            compileNotes(trk?.notes.orEmpty())
        }

        val sortedBlocks = project.arrangeBlocks.sortedBy { it.startStep }
        val compiledBlocks = Array(sortedBlocks.size) { idx ->
            val blk = sortedBlocks[idx]
            val trkIdx = trackIdToIndex[blk.trackId] ?: 0
            val srcTypeOrd = blk.sourceTrackType?.ordinal
                ?: project.arrangeTracks.getOrNull(trkIdx)?.trackType?.ordinal
                ?: -1
            val notes = when {
                blk.inlineNotes.isNotEmpty() -> compileNotes(blk.inlineNotes)
                srcTypeOrd in trackNotesPool.indices -> trackNotesPool[srcTypeOrd]
                else -> emptyArray()
            }
            val clipReg = blk.sourceClipId?.let { DspAudioEngine.getRegisteredLoopEntry(it) }
            val startSamp = SongSampleClock.stepStartSample(
                globalStep = blk.startStep.toLong(),
                bpm = safeBpm,
                sampleRate = sampleRate,
                timeSignatureNumerator = safeTimeSig,
                swing = project.swing,
            )
            val clipLoopSteps = project.audioLoopClips
                .firstOrNull { it.id == blk.sourceClipId }
                ?.let { it.bars.coerceIn(1, 32) * stepsPerBar }
                ?: blk.lengthSteps.coerceAtLeast(stepsPerBar)
            val clipLoopSamples = ((clipLoopSteps.toDouble() / SongSampleClock.STEPS_PER_BEAT) *
                SongSampleClock.samplesPerBeat(safeBpm, sampleRate)).toLong().coerceAtLeast(1L)

            val customDrums = if (blk.inlineDrumSteps.isNotEmpty()) {
                compileDrumRows(blk.inlineDrumSteps, sampleRate)
            } else {
                null
            }
            CompiledBlock(
                trackIndex = trkIdx,
                kindOrdinal = blk.kind.ordinal,
                startStep = blk.startStep,
                endStep = blk.endStep,
                offsetSteps = blk.offsetSteps.coerceAtLeast(0),
                patternSteps = project.sequencerStepCount.coerceIn(16, 64),
                slotOrdinal = (blk.sourcePatternSlot ?: project.activePatternSlot).ordinal,
                sourceTrackOrdinal = srcTypeOrd,
                gain = blk.gain.coerceIn(0f, 1.5f),
                muted = blk.muted,
                notes = notes,
                customDrumRows = customDrums,
                startSample = startSamp,
                clipLeft = clipReg?.left,
                clipRight = clipReg?.right,
                clipSampleRate = clipReg?.sampleRate ?: sampleRate,
                clipLoopSamples = clipLoopSamples,
            )
        }

        return CompiledArrangementSnapshot(
            bpm = safeBpm,
            sampleRate = sampleRate,
            timeSignatureNumerator = safeTimeSig,
            swing = project.swing.coerceIn(0f, 0.5f),
            masterGain = project.masterGain.coerceIn(0f, 1.5f),
            stepsPerBar = stepsPerBar,
            totalBars = totalBars,
            totalSteps = totalSteps,
            totalSongSamples = totalSongSamples,
            loopEnabled = project.arrangeLoopZoneEnabled,
            loopStartBar = loopStartBar,
            loopEndBar = loopEndBar,
            loopStartSample = loopStartSample,
            loopEndSample = loopEndSample,
            metronomeEnabled = project.metronomeEnabled || metronomeOverride,
            metronomeVolume = metronomeVolume.coerceIn(0.05f, 1.25f),
            randomSeed = project.randomSeed,
            hasAnyTrackSolo = hasAnySolo,
            tracks = compiledTracks,
            sections = compiledSections,
            blocks = compiledBlocks,
            drumBanks = compiledDrumBanks,
            drumRowHasSolo = drumHasSolo,
        )
    }

    private fun compileDrumRows(
        rows: List<com.example.domain.model.DrumPatternRow>,
        sampleRate: Int,
    ): Array<CompiledDrumRow> = Array(rows.size) { rIdx ->
        val row = rows[rIdx]
        val sLen = row.steps.size.coerceAtLeast(16)
        val active = BooleanArray(sLen)
        val vel = FloatArray(sLen)
        val prob = IntArray(sLen)
        val ratch = IntArray(sLen)
        val flam = BooleanArray(sLen)
        val acc = BooleanArray(sLen)
        val panL = FloatArray(sLen)
        val panR = FloatArray(sLen)
        for (s in 0 until sLen) {
            val d = row.detailAt(s)
            active[s] = d.active
            vel[s] = d.velocity.coerceIn(0.05f, 1.0f)
            prob[s] = d.probability.coerceIn(0, 100)
            ratch[s] = d.ratchet.coerceIn(1, 4)
            flam[s] = d.flam
            acc[s] = d.accent
            val (pl, pr) = DspAudioEngine.equalPowerGains(d.pan.coerceIn(-1f, 1f))
            panL[s] = pl
            panR[s] = pr
        }
        val custom = DspAudioEngine.getAssignedSampleEntry(row.voice)
        CompiledDrumRow(
            voiceOrdinal = row.voice.ordinal,
            isPercGroup = row.voice.group == "Perc",
            muted = row.muted,
            solo = row.solo,
            stepCount = sLen,
            active = active,
            velocity = vel,
            probability = prob,
            ratchet = ratch,
            flam = flam,
            accent = acc,
            panL = panL,
            panR = panR,
            customPcm = custom?.pcmMono,
            customSampleRate = custom?.sampleRate ?: sampleRate,
        )
    }

    private fun compileNotes(notes: List<NoteEvent>): Array<CompiledNote> {
        if (notes.isEmpty()) return emptyArray()
        return Array(notes.size) { i ->
            val n = notes[i]
            CompiledNote(
                midiNote = n.midiNote,
                startStep = n.startStep,
                durationSteps = n.durationSteps.coerceAtLeast(1),
                velocity = n.velocity.coerceIn(0.05f, 1.0f),
                expression = n.expression.coerceIn(0.1f, 1.2f),
                freqHz = MusicTheory.midiToFrequency(n.midiNote),
            )
        }
    }
}

/**
 * Pre-allocated scratch workspace exclusively owned by the single real-time audio consumer.
 * Zero heap allocations occur after construction when rendering windows up to [maxFrames].
 */
class ArrangementRenderScratch(val maxFrames: Int = 2048) {
    companion object {
        const val MAX_SYNTH_VOICES = 32
        const val MAX_DRUM_VOICES = 24
    }

    class SynthVoiceSlot {
        var active = false
        var trackIndex = 0
        var ageSamples = 0
        var totalSamples = 0
        var releaseStartSample = 0
        var attackSamples = 128
        var decaySamples = 1024
        var sustain = 0.65f
        var releaseSamples = 1024
        var phase1 = 0.0
        var phase2 = 0.25
        var fmPhase1 = 0.0
        var fmPhase2 = 0.125
        var dt1 = 0.0
        var dt2 = 0.0
        var fmRatio = 2.0
        var fmIndex = 0.0
        var wtPos = 0.0
        var waveformOrd = 0
        var filterTypeOrd = 0
        var svfF = 0.25f
        var resQ = 0.7f
        var svfLow = 0f
        var svfBand = 0f
        var gainL = 0f
        var gainR = 0f
        var unison = 1
    }

    class DrumVoiceSlot {
        var active = false
        var voiceOrdinal = 0
        var ageSamples = 0
        var maxSamples = 6000
        var phase = 0.0
        var prevNoise = 0.0
        var gainL = 0f
        var gainR = 0f
        var isKick = false
        var customPcm: ShortArray? = null
        var customPos = 0.0
        var customRateRatio = 1.0
        var rngState = 1337L
    }

    val synthVoices = Array(MAX_SYNTH_VOICES) { SynthVoiceSlot() }
    val drumVoices = Array(MAX_DRUM_VOICES) { DrumVoiceSlot() }
    val mixL = FloatArray(maxFrames)
    val mixR = FloatArray(maxFrames)
    val stereoOut = FloatArray(maxFrames * 2)
    val pcmOut = ShortArray(maxFrames * 2)

    var clickSamplesLeft = 0
    var clickTotalSamples = 1
    var clickPhase = 0.0
    var clickDt = 0.0
    var clickAmp = 0f

    var sidechainEnv = 1.0f
    var lastTriggeredStep = Long.MIN_VALUE
    var lastTriggeredBeat = Long.MIN_VALUE

    fun reset() {
        for (i in synthVoices.indices) synthVoices[i].active = false
        for (i in drumVoices.indices) drumVoices[i].active = false
        clickSamplesLeft = 0
        clickPhase = 0.0
        sidechainEnv = 1.0f
        lastTriggeredStep = Long.MIN_VALUE
        lastTriggeredBeat = Long.MIN_VALUE
    }
}

/**
 * Lock-free, zero-allocation, sample-accurate song timeline audio renderer.
 */
object ArrangementPlaybackEngine {

    /**
     * Maps an unconstrained running timeline sample into `[0, totalSongSamples)` or wraps cleanly
     * inside `[loopStartSample, loopEndSample)` when zone loop is enabled.
     */
    fun wrapSongSample(rawSample: Long, snap: CompiledArrangementSnapshot): Long {
        if (snap.loopEnabled && snap.loopEndSample > snap.loopStartSample) {
            val loopLen = snap.loopEndSample - snap.loopStartSample
            return if (rawSample < snap.loopStartSample) {
                rawSample.coerceAtLeast(0L)
            } else {
                snap.loopStartSample + ((rawSample - snap.loopStartSample) % loopLen)
            }
        }
        val total = snap.totalSongSamples.coerceAtLeast(1L)
        return rawSample % total
    }

    /**
     * Renders [frameCount] stereo float samples cleanly into [scratch.stereoOut].
     * Returns the next raw song sample cursor after [frameCount] frames.
     *
     * STRICT GUARANTEE: ZERO locks, ZERO heap allocations inside this method.
     */
    fun renderWindowLockFree(
        rawStartSample: Long,
        frameCount: Int,
        snap: CompiledArrangementSnapshot,
        scratch: ArrangementRenderScratch,
    ): Long {
        val count = frameCount.coerceIn(1, scratch.maxFrames)
        val mixL = scratch.mixL
        val mixR = scratch.mixR
        val out = scratch.stereoOut
        val sr = snap.sampleRate.toDouble()
        val scAttack = exp(-1.0 / (sr * 0.0025)).toFloat()
        val scRelease = exp(-1.0 / (sr * 0.12)).toFloat()

        // Find initial next beat and next step aligned to wrapped song position
        val firstSongSample = wrapSongSample(rawStartSample, snap)
        var currentBeatIdx = ((firstSongSample.toDouble() / SongSampleClock.samplesPerBeat(snap.bpm, snap.sampleRate)).toLong() - 1L).coerceAtLeast(0L)
        var nextBeatSample = SongSampleClock.beatStartSample(currentBeatIdx, snap.bpm, snap.sampleRate)
        while (nextBeatSample < firstSongSample) {
            currentBeatIdx++
            nextBeatSample = SongSampleClock.beatStartSample(currentBeatIdx, snap.bpm, snap.sampleRate)
        }

        var currentStepIdx = (SongSampleClock.sampleToGlobalStep(firstSongSample, snap.bpm, snap.sampleRate) - 1L).coerceAtLeast(0L)
        var nextStepSample = SongSampleClock.stepStartSample(currentStepIdx, snap.bpm, snap.sampleRate, snap.timeSignatureNumerator, snap.swing)
        while (nextStepSample < firstSongSample) {
            currentStepIdx++
            nextStepSample = SongSampleClock.stepStartSample(currentStepIdx, snap.bpm, snap.sampleRate, snap.timeSignatureNumerator, snap.swing)
        }

        var prevSongSample = -1L
        val masterGain = snap.masterGain

        for (f in 0 until count) {
            val effSample = wrapSongSample(rawStartSample + f.toLong(), snap)

            // Handle loop wrap discontinuity cleanly mid-buffer without allocation
            if (prevSongSample >= 0L && effSample < prevSongSample) {
                scratch.lastTriggeredBeat = Long.MIN_VALUE
                scratch.lastTriggeredStep = Long.MIN_VALUE
                currentBeatIdx = ((effSample.toDouble() / SongSampleClock.samplesPerBeat(snap.bpm, snap.sampleRate)).toLong() - 1L).coerceAtLeast(0L)
                nextBeatSample = SongSampleClock.beatStartSample(currentBeatIdx, snap.bpm, snap.sampleRate)
                while (nextBeatSample < effSample) {
                    currentBeatIdx++
                    nextBeatSample = SongSampleClock.beatStartSample(currentBeatIdx, snap.bpm, snap.sampleRate)
                }
                currentStepIdx = (SongSampleClock.sampleToGlobalStep(effSample, snap.bpm, snap.sampleRate) - 1L).coerceAtLeast(0L)
                nextStepSample = SongSampleClock.stepStartSample(currentStepIdx, snap.bpm, snap.sampleRate, snap.timeSignatureNumerator, snap.swing)
                while (nextStepSample < effSample) {
                    currentStepIdx++
                    nextStepSample = SongSampleClock.stepStartSample(currentStepIdx, snap.bpm, snap.sampleRate, snap.timeSignatureNumerator, snap.swing)
                }
            }
            prevSongSample = effSample

            // 1. Sample-accurate beat & metronome trigger
            if (effSample == nextBeatSample && scratch.lastTriggeredBeat != currentBeatIdx) {
                scratch.lastTriggeredBeat = currentBeatIdx
                if (snap.metronomeEnabled) {
                    val isDownbeat = (currentBeatIdx % snap.timeSignatureNumerator.toLong()) == 0L
                    val freq = if (isDownbeat) 1760.0 else 880.0
                    val dur = (snap.sampleRate * 0.024).toInt().coerceAtLeast(64)
                    scratch.clickTotalSamples = dur
                    scratch.clickSamplesLeft = dur
                    scratch.clickPhase = 0.0
                    scratch.clickDt = (2.0 * PI * freq) / sr
                    scratch.clickAmp = snap.metronomeVolume * (if (isDownbeat) 0.92f else 0.65f)
                }
                currentBeatIdx++
                nextBeatSample = SongSampleClock.beatStartSample(currentBeatIdx, snap.bpm, snap.sampleRate)
            }

            // 2. Sample-accurate step trigger
            var kickHitOnFrame = false
            if (effSample == nextStepSample && scratch.lastTriggeredStep != currentStepIdx) {
                scratch.lastTriggeredStep = currentStepIdx
                kickHitOnFrame = triggerStepEventsLockFree(currentStepIdx.toInt(), snap, scratch)
                currentStepIdx++
                nextStepSample = SongSampleClock.stepStartSample(currentStepIdx, snap.bpm, snap.sampleRate, snap.timeSignatureNumerator, snap.swing)
            }

            val scTarget = if (kickHitOnFrame) 0.45f else 1.0f
            val scCoeff = if (scTarget < scratch.sidechainEnv) scAttack else scRelease
            scratch.sidechainEnv = scTarget + (scratch.sidechainEnv - scTarget) * scCoeff
            val scGain = scratch.sidechainEnv.coerceIn(0.35f, 1.0f)

            var sumL = 0f
            var sumR = 0f

            // 3. Mix active Audio blocks directly at exact sample position (no allocs)
            for (bIdx in snap.blocks.indices) {
                val blk = snap.blocks[bIdx]
                if (blk.muted || blk.kindOrdinal != ArrangeBlockKind.AUDIO.ordinal) continue
                val cLeft = blk.clipLeft ?: continue
                val cRight = blk.clipRight ?: continue
                if (cLeft.isEmpty() || effSample < blk.startSample) continue
                val trk = snap.tracks[blk.trackIndex]
                if (trk.muted || (snap.hasAnyTrackSolo && !trk.solo)) continue
                val endSample = SongSampleClock.stepStartSample(
                    blk.endStep.toLong(),
                    snap.bpm,
                    snap.sampleRate,
                    snap.timeSignatureNumerator,
                    snap.swing,
                )
                if (effSample >= endSample) continue

                val relSample = (effSample - blk.startSample) % blk.clipLoopSamples.coerceAtLeast(1L)
                val ratio = blk.clipSampleRate.toDouble() / sr
                val srcPos = relSample.toDouble() * ratio
                val idx0 = srcPos.toInt()
                if (idx0 in cLeft.indices) {
                    val gain = blk.gain * trk.volume * 0.9f
                    sumL += (cLeft[idx0] / 32768f) * gain
                    sumR += (cRight[idx0] / 32768f) * gain
                }
            }

            // 4. Advance active Drum voices
            for (dIdx in scratch.drumVoices.indices) {
                val dv = scratch.drumVoices[dIdx]
                if (!dv.active) continue
                val cPcm = dv.customPcm
                val sampleVal = if (cPcm != null && cPcm.isNotEmpty()) {
                    val p0 = dv.customPos.toInt()
                    if (p0 >= cPcm.size) {
                        dv.active = false
                        0f
                    } else {
                        val v = cPcm[p0] / 32768f
                        dv.customPos += dv.customRateRatio
                        v
                    }
                } else {
                    renderDrumSample(dv, sr)
                }
                sumL += sampleVal * dv.gainL
                sumR += sampleVal * dv.gainR
                dv.ageSamples++
                if (dv.ageSamples >= dv.maxSamples) dv.active = false
            }

            // 5. Advance active Synth voices
            for (vIdx in scratch.synthVoices.indices) {
                val sv = scratch.synthVoices[vIdx]
                if (!sv.active) continue
                val env = computeVoiceAdsr(sv)
                if (env <= 0.0001f && sv.ageSamples >= sv.releaseStartSample) {
                    sv.active = false
                    continue
                }
                sv.phase1 += sv.dt1
                if (sv.phase1 >= 1.0) sv.phase1 -= floor(sv.phase1)
                sv.fmPhase1 += sv.dt1 * sv.fmRatio
                if (sv.fmPhase1 >= 1.0) sv.fmPhase1 -= floor(sv.fmPhase1)
                var osc = sampleOscPrimitive(sv.waveformOrd, sv.phase1, sv.dt1, sv.wtPos, sv.fmPhase1, sv.fmIndex)
                if (sv.unison >= 2) {
                    sv.phase2 += sv.dt2
                    if (sv.phase2 >= 1.0) sv.phase2 -= floor(sv.phase2)
                    sv.fmPhase2 += sv.dt2 * sv.fmRatio
                    if (sv.fmPhase2 >= 1.0) sv.fmPhase2 -= floor(sv.fmPhase2)
                    osc = (osc + sampleOscPrimitive(sv.waveformOrd, sv.phase2, sv.dt2, sv.wtPos, sv.fmPhase2, sv.fmIndex)) * 0.55
                }
                val raw = (osc * env * scGain).toFloat()
                // 2x oversampled SVF
                var svfHigh = 0f
                for (os in 0 until 2) {
                    sv.svfLow += sv.svfF * sv.svfBand
                    svfHigh = raw - sv.svfLow - sv.resQ * sv.svfBand
                    sv.svfBand += sv.svfF * svfHigh
                    sv.svfLow = sv.svfLow.coerceIn(-3f, 3f)
                    sv.svfBand = sv.svfBand.coerceIn(-3f, 3f)
                }
                val filtered = when (sv.filterTypeOrd) {
                    FilterType.HIGH_PASS.ordinal -> svfHigh
                    FilterType.BAND_PASS.ordinal -> sv.svfBand
                    else -> sv.svfLow
                }
                sumL += filtered * sv.gainL
                sumR += filtered * sv.gainR
                sv.ageSamples++
                if (sv.ageSamples >= sv.totalSamples) sv.active = false
            }

            // 6. Metronome click impulse
            var clickVal = 0f
            if (scratch.clickSamplesLeft > 0) {
                val env = scratch.clickSamplesLeft.toFloat() / scratch.clickTotalSamples.toFloat()
                clickVal = (sin(scratch.clickPhase) * env * scratch.clickAmp).toFloat()
                scratch.clickPhase += scratch.clickDt
                scratch.clickSamplesLeft--
            }

            val limL = (tanh((sumL * masterGain + clickVal).toDouble()).toFloat()).coerceIn(-1f, 1f)
            val limR = (tanh((sumR * masterGain + clickVal).toDouble()).toFloat()).coerceIn(-1f, 1f)
            mixL[f] = limL
            mixR[f] = limR
            out[f * 2] = limL
            out[f * 2 + 1] = limR
        }

        return wrapSongSample(rawStartSample + count.toLong(), snap)
    }

    private fun triggerStepEventsLockFree(
        globalStep: Int,
        snap: CompiledArrangementSnapshot,
        scratch: ArrangementRenderScratch,
    ): Boolean {
        // Locate section metadata without allocation
        var secEnergy = 1.0f
        var activeTrackMask = -1
        for (sIdx in snap.sections.indices) {
            val sec = snap.sections[sIdx]
            if (globalStep >= sec.startStep && globalStep < sec.endStep) {
                secEnergy = sec.energy
                activeTrackMask = sec.activeTrackMask
                break
            }
        }

        var kickTriggered = false
        val stepSamplesApprox = SongSampleClock.samplesPerBeat(snap.bpm, snap.sampleRate) / SongSampleClock.STEPS_PER_BEAT.toDouble()

        for (bIdx in snap.blocks.indices) {
            val blk = snap.blocks[bIdx]
            if (blk.muted || globalStep < blk.startStep || globalStep >= blk.endStep) continue
            val trk = snap.tracks[blk.trackIndex]
            if (trk.muted || (snap.hasAnyTrackSolo && !trk.solo) || trk.volume <= 0.01f) continue
            if (activeTrackMask != -1 && trk.trackTypeOrdinal >= 0) {
                if ((activeTrackMask and (1 shl trk.trackTypeOrdinal)) == 0) continue
            }

            val localStep = (globalStep - blk.startStep + blk.offsetSteps) % blk.patternSteps.coerceAtLeast(1)

            if (blk.kindOrdinal == ArrangeBlockKind.PATTERN.ordinal &&
                (trk.trackTypeOrdinal == TrackType.DRUMS.ordinal || trk.trackTypeOrdinal == TrackType.PERCUSSIONS.ordinal)
            ) {
                val bankRows = blk.customDrumRows ?: snap.drumBanks[blk.slotOrdinal.coerceIn(0, snap.drumBanks.lastIndex)]
                val rowHasSolo = if (blk.customDrumRows != null) false else snap.drumRowHasSolo[blk.slotOrdinal.coerceIn(0, snap.drumRowHasSolo.lastIndex)]
                val wantPerc = trk.trackTypeOrdinal == TrackType.PERCUSSIONS.ordinal
                for (rIdx in bankRows.indices) {
                    val row = bankRows[rIdx]
                    if (row.isPercGroup != wantPerc) continue
                    if (row.muted || (rowHasSolo && !row.solo)) continue
                    val stepIdx = localStep % row.stepCount
                    if (!row.active[stepIdx]) continue
                    val prob = row.probability[stepIdx]
                    val roll = ((globalStep * 997 + rIdx * 31 + snap.randomSeed).toInt() and 0x7FFFFFFF) % 100
                    if (prob < 100 && roll >= prob) continue
                    val acc = if (row.accent[stepIdx]) 1.24f else 1.0f
                    val gain = row.velocity[stepIdx] * acc * trk.volume * blk.gain * 0.42f * secEnergy
                    allocateDrumVoice(
                        scratch = scratch,
                        row = row,
                        gainL = gain * row.panL[stepIdx],
                        gainR = gain * row.panR[stepIdx],
                        sampleRate = snap.sampleRate,
                        seed = globalStep.toLong() * 31L + rIdx,
                    )
                    if (row.voiceOrdinal == DrumVoice.KICK.ordinal) kickTriggered = true
                }
            } else if (blk.kindOrdinal == ArrangeBlockKind.MIDI.ordinal || blk.kindOrdinal == ArrangeBlockKind.PATTERN.ordinal) {
                val notes = blk.notes
                for (nIdx in notes.indices) {
                    val note = notes[nIdx]
                    val noteStep = note.startStep % blk.patternSteps.coerceAtLeast(1)
                    if (noteStep != localStep) continue
                    val noteSamples = (note.durationSteps * stepSamplesApprox).toInt().coerceAtLeast(128)
                    val g = (trk.volume * blk.gain * secEnergy * 0.38f * note.velocity * note.expression)
                    allocateSynthVoice(
                        scratch = scratch,
                        trackIndex = blk.trackIndex,
                        trk = trk,
                        freqHz = note.freqHz,
                        totalSamples = noteSamples,
                        gain = g,
                        sampleRate = snap.sampleRate,
                    )
                }
            }
        }
        return kickTriggered
    }

    private fun allocateDrumVoice(
        scratch: ArrangementRenderScratch,
        row: CompiledDrumRow,
        gainL: Float,
        gainR: Float,
        sampleRate: Int,
        seed: Long,
    ) {
        var slot = scratch.drumVoices[0]
        var maxAge = -1
        var foundFree = false
        for (i in scratch.drumVoices.indices) {
            val cand = scratch.drumVoices[i]
            if (!cand.active) {
                slot = cand
                foundFree = true
                break
            }
            if (cand.ageSamples > maxAge) {
                maxAge = cand.ageSamples
                slot = cand
            }
        }
        if (!foundFree) {
            // Voice stealing oldest slot cleanly without allocation
        }
        slot.active = true
        slot.voiceOrdinal = row.voiceOrdinal
        slot.ageSamples = 0
        slot.maxSamples = (sampleRate * 0.28).toInt().coerceAtLeast(512)
        slot.phase = 0.0
        slot.prevNoise = 0.0
        slot.gainL = gainL
        slot.gainR = gainR
        slot.isKick = row.voiceOrdinal == DrumVoice.KICK.ordinal
        slot.customPcm = row.customPcm
        slot.customPos = 0.0
        slot.customRateRatio = row.customSampleRate.toDouble() / sampleRate.toDouble()
        slot.rngState = seed xor 0x5DEECE66DL
    }

    private fun allocateSynthVoice(
        scratch: ArrangementRenderScratch,
        trackIndex: Int,
        trk: CompiledArrangeTrack,
        freqHz: Double,
        totalSamples: Int,
        gain: Float,
        sampleRate: Int,
    ) {
        var slot = scratch.synthVoices[0]
        var maxAge = -1
        for (i in scratch.synthVoices.indices) {
            val cand = scratch.synthVoices[i]
            if (!cand.active) {
                slot = cand
                break
            }
            if (cand.ageSamples > maxAge) {
                maxAge = cand.ageSamples
                slot = cand
            }
        }
        slot.active = true
        slot.trackIndex = trackIndex
        slot.ageSamples = 0
        slot.totalSamples = totalSamples
        slot.releaseStartSample = (totalSamples - trk.releaseSamples).coerceAtLeast(trk.attackSamples)
        slot.attackSamples = trk.attackSamples
        slot.decaySamples = trk.decaySamples
        slot.sustain = trk.sustain
        slot.releaseSamples = trk.releaseSamples
        slot.phase1 = 0.0
        slot.phase2 = 0.25
        slot.fmPhase1 = 0.0
        slot.fmPhase2 = 0.125
        slot.dt1 = freqHz / sampleRate.toDouble()
        slot.dt2 = (freqHz * trk.detuneRatio) / sampleRate.toDouble()
        slot.fmRatio = trk.fmRatio
        slot.fmIndex = trk.fmIndex
        slot.wtPos = trk.wavetablePos
        slot.waveformOrd = trk.waveformOrdinal
        slot.filterTypeOrd = trk.filterTypeOrdinal
        slot.svfF = trk.baseSvfF
        slot.resQ = trk.resQ
        slot.svfLow = 0f
        slot.svfBand = 0f
        slot.gainL = gain * trk.panL
        slot.gainR = gain * trk.panR
        slot.unison = trk.unison
    }

    private fun computeVoiceAdsr(sv: ArrangementRenderScratch.SynthVoiceSlot): Float {
        val age = sv.ageSamples
        return when {
            age < sv.attackSamples -> age.toFloat() / sv.attackSamples.coerceAtLeast(1)
            age < sv.attackSamples + sv.decaySamples -> {
                val d = (age - sv.attackSamples).toFloat() / sv.decaySamples.coerceAtLeast(1)
                1f - (1f - sv.sustain) * d
            }
            age < sv.releaseStartSample -> sv.sustain
            else -> {
                val r = (age - sv.releaseStartSample).toFloat() / sv.releaseSamples.coerceAtLeast(1)
                (sv.sustain * (1f - r)).coerceAtLeast(0f)
            }
        }
    }

    private fun renderDrumSample(dv: ArrangementRenderScratch.DrumVoiceSlot, sr: Double): Float {
        val t = dv.ageSamples.toDouble() / sr
        // Deterministic fast XorShift64 noise (zero allocation)
        var x = dv.rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 7)
        x = x xor (x shl 17)
        dv.rngState = x
        val noise = ((x and 0xFFFFFFL).toDouble() / 8388608.0) - 1.0

        val raw = when (dv.voiceOrdinal) {
            DrumVoice.KICK.ordinal -> {
                val freq = 48.0 + 148.0 * exp(-t * 28.0)
                dv.phase += 2.0 * PI * freq / sr
                (sin(dv.phase) * exp(-t * 14.0) * 1.45).toFloat()
            }
            DrumVoice.SNARE.ordinal -> {
                ((noise * 0.65 * exp(-t * 19.0)) + (sin(2.0 * PI * 185.0 * t) * exp(-t * 24.0) * 0.55)).toFloat()
            }
            DrumVoice.HI_HAT.ordinal, DrumVoice.OPEN_HAT.ordinal -> {
                val hp = noise - dv.prevNoise
                dv.prevNoise = noise
                val dec = if (dv.voiceOrdinal == DrumVoice.OPEN_HAT.ordinal) 9.5 else 48.0
                (hp * exp(-t * dec) * 0.5).toFloat()
            }
            DrumVoice.CLAP.ordinal -> {
                val burst = if (t < 0.012 || (t > 0.018 && t < 0.032)) 1.0 else exp(-(t - 0.032).coerceAtLeast(0.0) * 28.0)
                (noise * burst * 0.65).toFloat()
            }
            else -> {
                val freq = 220.0 + 110.0 * exp(-t * 22.0)
                dv.phase += 2.0 * PI * freq / sr
                (sin(dv.phase) * exp(-t * 15.0) * 0.85).toFloat()
            }
        }
        val ramp = min(1f, dv.ageSamples / (sr * 0.0012).toFloat().coerceAtLeast(1f))
        return raw * ramp
    }

    private fun sampleOscPrimitive(
        waveformOrd: Int,
        phase: Double,
        dt: Double,
        wtPos: Double,
        fmPhase: Double,
        fmIndex: Double,
    ): Double {
        return when (waveformOrd) {
            OscillatorWaveform.SINE.ordinal -> sin(2.0 * PI * phase)
            OscillatorWaveform.TRIANGLE.ordinal -> 1.0 - 4.0 * abs(phase - 0.5)
            OscillatorWaveform.SQUARE.ordinal -> if (phase < 0.5) 0.78 else -0.78
            OscillatorWaveform.PULSE.ordinal -> if (phase < 0.28) 0.85 else -0.45
            OscillatorWaveform.FM.ordinal -> sin(2.0 * PI * phase + fmIndex * sin(2.0 * PI * fmPhase))
            OscillatorWaveform.WAVETABLE.ordinal -> {
                val s1 = sin(2.0 * PI * phase)
                val s2 = (2.0 * phase - 1.0)
                s1 * (1.0 - wtPos) + s2 * wtPos
            }
            OscillatorWaveform.NOISE.ordinal -> {
                val bits = (phase * 4096.0).toLong()
                var z = bits xor (bits ushr 33)
                z = z * -4658895280553007687L
                ((z and 0xFFFFFFL).toDouble() / 8388608.0) - 1.0
            }
            else -> {
                // SAW with PolyBLEP
                val blep = when {
                    dt > 0.0 && phase < dt -> {
                        val x = phase / dt
                        x + x - x * x - 1.0
                    }
                    dt > 0.0 && phase > 1.0 - dt -> {
                        val x = (phase - 1.0) / dt
                        x * x + x + x + 1.0
                    }
                    else -> 0.0
                }
                (2.0 * phase - 1.0) - blep
            }
        }
    }
}
