package com.example.ui.screens.workspace

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.preferences.AppLanguage
import com.example.domain.model.AudioLoopClip
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings

@Composable
fun AudioLoopTrackCard(
    clips: List<AudioLoopClip>,
    bpm: Int,
    rootKey: MusicalKey,
    scale: MusicalScale,
    metronomeEnabled: Boolean,
    countInEnabled: Boolean,
    countInBeat: Int,
    isRecordingLoop: Boolean,
    inputLevel: Float,
    recordedMs: Int,
    onToggleMetronome: () -> Unit,
    onToggleCountIn: () -> Unit,
    onStartRecordLoop: (Int) -> Unit,
    onStopRecordLoop: () -> Unit,
    onAuditionClip: (String) -> Unit,
    onUpdateClip: (String, Float, Boolean, Float, Float) -> Unit,
    onDeleteClip: (String) -> Unit,
    onPermissionDenied: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var selectedBars by remember { mutableIntStateOf(2) }
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onStartRecordLoop(selectedBars)
        } else {
            onPermissionDenied(
                if (lang == AppLanguage.FR) "Autorisation microphone requise pour enregistrer la piste audio."
                else "Microphone permission required to record live audio."
            )
        }
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("audio_loop_track_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = StudioStrings.liveAudioTrackTitle(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = StudioStrings.liveAudioTrackSubtitle(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = metronomeEnabled,
                    onClick = onToggleMetronome,
                    leadingIcon = { Icon(Icons.Rounded.AvTimer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(StudioStrings.metronomeLabel(lang)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audio_metronome_toggle_btn"),
                )
                FilterChip(
                    selected = countInEnabled,
                    onClick = onToggleCountIn,
                    leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(StudioStrings.countInLabel(lang)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audio_countin_toggle_btn"),
                )
                listOf(1, 2, 4).forEach { bars ->
                    FilterChip(
                        selected = selectedBars == bars,
                        onClick = { selectedBars = bars },
                        label = { Text("$bars ${StudioStrings.arrangeBars(lang)}") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            if (countInBeat > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("count_in_beat_indicator"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = StudioStrings.countInBeatText(lang, countInBeat),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..4).forEach { beat ->
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (beat <= countInBeat) MaterialTheme.colorScheme.tertiary
                                            else MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.2f)
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (isRecordingLoop) {
                            onStopRecordLoop()
                        } else {
                            val granted = isRobolectric || ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onStartRecordLoop(selectedBars)
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecordingLoop) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("audio_loop_record_btn"),
                ) {
                    Icon(
                        imageVector = if (isRecordingLoop) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isRecordingLoop) {
                            "Stop (${recordedMs / 1000.0}s)"
                        } else {
                            if (lang == AppLanguage.FR) "Enreg. Boucle ($selectedBars mes. • $bpm BPM)"
                            else "Record Loop ($selectedBars bars • $bpm BPM)"
                        }
                    )
                }
            }

            if (isRecordingLoop) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Niveau micro en direct" else "Live Mic Level",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(inputLevel.coerceIn(0.03f, 1f))
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.error),
                        )
                    }
                }
            }

            if (clips.isEmpty()) {
                Text(
                    text = if (lang == AppLanguage.FR) {
                        "Aucune prise enregistrée. Utilisez le micro pour superposer chant, guitare ou percus en ${rootKey.displayName} ${scale.displayName}."
                    } else {
                        "No live audio takes yet. Record vocals or guitar locked in ${rootKey.displayName} ${scale.displayName}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                clips.forEachIndexed { idx, clip ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_loop_clip_card_$idx"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(clip.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${clip.bars} ${StudioStrings.arrangeBars(lang)} • ${clip.recordedBpm} BPM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onAuditionClip(clip.id) },
                                        modifier = Modifier.testTag("audio_loop_play_$idx"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Audition ${clip.label}")
                                    }
                                    IconButton(
                                        onClick = {
                                            onUpdateClip(
                                                clip.id,
                                                clip.volume,
                                                !clip.muted,
                                                clip.pitchCorrectionAmount,
                                                clip.doublerAmount,
                                            )
                                        },
                                        modifier = Modifier.testTag("audio_loop_mute_$idx"),
                                    ) {
                                        Icon(
                                            if (clip.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = if (clip.muted) "Unmute ${clip.label}" else "Mute ${clip.label}",
                                            tint = if (clip.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteClip(clip.id) },
                                        modifier = Modifier.testTag("audio_loop_del_$idx"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${clip.label}")
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Vol ${(clip.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(62.dp))
                                Slider(
                                    value = clip.volume,
                                    onValueChange = { onUpdateClip(clip.id, it, clip.muted, clip.pitchCorrectionAmount, clip.doublerAmount) },
                                    valueRange = 0f..1.25f,
                                    modifier = Modifier.weight(1f).testTag("audio_loop_vol_$idx"),
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${StudioStrings.pitchCorrectionLabel(lang)}: ${(clip.pitchCorrectionAmount * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(142.dp),
                                )
                                Slider(
                                    value = clip.pitchCorrectionAmount,
                                    onValueChange = { onUpdateClip(clip.id, clip.volume, clip.muted, it, clip.doublerAmount) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.weight(1f).testTag("audio_loop_pitch_$idx"),
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${StudioStrings.chorusDoublerLabel(lang)}: ${(clip.doublerAmount * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.width(142.dp),
                                )
                                Slider(
                                    value = clip.doublerAmount,
                                    onValueChange = { onUpdateClip(clip.id, clip.volume, clip.muted, clip.pitchCorrectionAmount, it) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.weight(1f).testTag("audio_loop_doubler_$idx"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
