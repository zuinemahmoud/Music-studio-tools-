package com.example.ui.screens.workspace

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.domain.model.DrumVoice
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.StatusErrorDark
import com.example.ui.theme.StatusSuccessDark

@Composable
fun MicSampleRecorderCard(
    isRecording: Boolean,
    inputLevel: Float,
    recordedMs: Int,
    onStartRecording: (DrumVoice) -> Unit,
    onStopRecording: () -> Unit,
    onAuditionVoice: (DrumVoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    var selectedVoice by remember { mutableStateOf(DrumVoice.SNARE) }
    var permissionDenied by remember { mutableStateOf(false) }

    val animLevel by animateFloatAsState(
        targetValue = inputLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 70),
        label = "mic_level",
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) {
            onStartRecording(selectedVoice)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, if (isRecording) StatusErrorDark else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mic_recorder_card"),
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
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = if (isRecording) StatusErrorDark else MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = if (lang == AppLanguage.FR) "Enregistreur Micro → Pad Batterie" else "Mic Recorder → Drum Pad",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (lang == AppLanguage.FR) {
                                "Capture jusqu'à 4 s avec coupe de silence et normalisation auto."
                            } else {
                                "Captures up to 4s with auto silence trim & -1 dBFS normalization."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isRecording || recordedMs > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = (if (isRecording) StatusErrorDark else StatusSuccessDark).copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${"%.2f".format(recordedMs / 1000f)}s",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isRecording) StatusErrorDark else StatusSuccessDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Target DrumVoice pad selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DrumVoice.entries.forEach { voice ->
                    FilterChip(
                        selected = selectedVoice == voice,
                        onClick = { if (!isRecording) selectedVoice = voice },
                        label = { Text(voice.label, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mic_target_${voice.name.lowercase()}"),
                    )
                }
            }

            // Live input level meter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animLevel)
                        .height(10.dp)
                        .background(if (animLevel > 0.85f) StatusErrorDark else MaterialTheme.colorScheme.primary),
                )
            }

            if (permissionDenied) {
                Text(
                    text = if (lang == AppLanguage.FR) {
                        "Autorisation micro refusée — activez-la dans les réglages Android pour enregistrer."
                    } else {
                        "Microphone permission denied — enable it in Android settings to record."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (isRecording) {
                            onStopRecording()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                permissionDenied = false
                                onStartRecording(selectedVoice)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = if (isRecording) {
                        ButtonDefaults.buttonColors(containerColor = StatusErrorDark)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("mic_record_toggle_btn"),
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isRecording) {
                            if (lang == AppLanguage.FR) "Arrêter & Assigner" else "Stop & Assign"
                        } else {
                            if (lang == AppLanguage.FR) "Enregistrer ${selectedVoice.label}" else "Record ${selectedVoice.label}"
                        }
                    )
                }

                OutlinedButton(
                    onClick = { onAuditionVoice(selectedVoice) },
                    enabled = !isRecording,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mic_audition_btn"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (lang == AppLanguage.FR) "Écouter" else "Play")
                }
            }
        }
    }
}
