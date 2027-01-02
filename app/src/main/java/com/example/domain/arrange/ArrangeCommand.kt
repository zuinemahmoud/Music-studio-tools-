package com.example.domain.arrange

import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ArrangeLaneKind
import com.example.domain.model.NoteEvent
import com.example.domain.model.PatternSlot
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType

/**
 * Unified command contract for EVERY arrangement edit (both manual UI gestures and AI actions).
 * Routing every mutation through [ArrangeCommandExecutor] guarantees uniform Undo/Redo history
 * and guarantees original pattern/track/audio assets are never destroyed.
 */
sealed interface ArrangeCommand {
    val label: String

    data class AddTrack(
        val name: String,
        val laneKind: ArrangeLaneKind,
        val trackType: TrackType? = laneKind.defaultTrackType,
        override val label: String = "Ajouter piste $name",
    ) : ArrangeCommand

    data class SetTrackState(
        val trackId: String,
        val muted: Boolean? = null,
        val solo: Boolean? = null,
        val locked: Boolean? = null,
        val volume: Float? = null,
        val pan: Float? = null,
        override val label: String = "Mixer piste",
    ) : ArrangeCommand

    data class AddBlock(
        val trackId: String,
        val kind: ArrangeBlockKind,
        val blockLabel: String,
        val startStep: Int,
        val lengthSteps: Int,
        val sourcePatternSlot: PatternSlot? = null,
        val sourceTrackType: TrackType? = null,
        val sourceClipId: String? = null,
        val sourceSampleId: String? = null,
        val inlineNotes: List<NoteEvent> = emptyList(),
        val inlineDrumSteps: List<com.example.domain.model.DrumPatternRow> = emptyList(),
        val linkedGroupId: String? = null,
        val originalBpm: Int? = null,
        val colorIndex: Int = 0,
        override val label: String = "Ajouter bloc $blockLabel",
    ) : ArrangeCommand

    data class MoveBlock(
        val blockId: String,
        val targetTrackId: String? = null,
        val newStartStep: Int,
        override val label: String = "Déplacer bloc",
    ) : ArrangeCommand

    data class ResizeBlock(
        val blockId: String,
        val newLengthSteps: Int,
        override val label: String = "Étirer bloc",
    ) : ArrangeCommand

    data class DuplicateBlock(
        val blockId: String,
        val targetStartStep: Int? = null,
        val linked: Boolean = true,
        override val label: String = "Dupliquer bloc",
    ) : ArrangeCommand

    data class DeleteBlock(
        val blockId: String,
        override val label: String = "Supprimer bloc",
    ) : ArrangeCommand

    data class SplitBlock(
        val blockId: String,
        val splitStep: Int,
        override val label: String = "Couper bloc",
    ) : ArrangeCommand

    data class ToggleBlockMute(
        val blockId: String,
        override val label: String = "Mute/Unmute bloc",
    ) : ArrangeCommand

    data class UnlinkBlock(
        val blockId: String,
        override val label: String = "Modifier seulement ici (dissocier)",
    ) : ArrangeCommand

    data class SetBlockPatternSlot(
        val blockId: String,
        val slot: PatternSlot,
        val applyToAllLinked: Boolean = true,
        override val label: String = if (applyToAllLinked) "Pattern ${slot.label} partout" else "Pattern ${slot.label} ici seulement",
    ) : ArrangeCommand

    data class SetBlockInlineNotes(
        val blockId: String,
        val notes: List<NoteEvent>,
        val applyToAllLinked: Boolean = false,
        override val label: String = if (applyToAllLinked) "Éditer notes partout" else "Éditer notes ici",
    ) : ArrangeCommand

    data class RenameBlock(
        val blockId: String,
        val newLabel: String,
        override val label: String = "Renommer bloc",
    ) : ArrangeCommand

    data class AddSection(
        val type: SectionType,
        val sectionLabel: String = type.label,
        val bars: Int = type.defaultBars,
        val energy: Float = type.defaultEnergy,
        val activeTracks: List<TrackType>,
        val filterSweep: Boolean = type == SectionType.BUILD_UP,
        val insertIndex: Int? = null,
        override val label: String = "Ajouter section ${type.label}",
    ) : ArrangeCommand

    data class RenameSection(
        val sectionId: String,
        val newLabel: String,
        override val label: String = "Renommer section",
    ) : ArrangeCommand

    data class ResizeSection(
        val sectionId: String,
        val newBars: Int,
        val shiftFollowingBlocks: Boolean = true,
        override val label: String = "Durée section ($newBars mes.)",
    ) : ArrangeCommand

    data class DoubleSection(
        val sectionId: String,
        override val label: String = "Doubler section",
    ) : ArrangeCommand

    data class DuplicateSection(
        val sectionId: String,
        override val label: String = "Dupliquer section",
    ) : ArrangeCommand

    data class DeleteSection(
        val sectionId: String,
        override val label: String = "Supprimer section",
    ) : ArrangeCommand

    data class MoveSection(
        val sectionId: String,
        val direction: Int, // -1 = left/earlier, +1 = right/later
        override val label: String = "Déplacer section",
    ) : ArrangeCommand

    data class InsertBars(
        val atBar: Int,
        val barCount: Int,
        override val label: String = "Insérer $barCount mesures",
    ) : ArrangeCommand

    data class SetLoopZone(
        val enabled: Boolean,
        val startBar: Int,
        val endBar: Int,
        override val label: String = if (enabled) "Zone boucle $startBar..$endBar" else "Boucle désactivée",
    ) : ArrangeCommand

    data class SetPlaybackMode(
        val enabled: Boolean,
        override val label: String = if (enabled) "Mode Arrangeur actif" else "Mode Pattern actif",
    ) : ArrangeCommand

    data class SetPlayheadBar(
        val bar: Int,
        override val label: String = "Position mesure ${bar + 1}",
    ) : ArrangeCommand

    data class Composite(
        override val label: String,
        val commands: List<ArrangeCommand>,
    ) : ArrangeCommand
}
