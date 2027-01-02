package com.example.ui.screens.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.audio.MidiControllerInfo
import com.example.domain.model.TrackType
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings

@Composable
fun MidiHardwareCard(
    midiSupported: Boolean,
    devices: List<MidiControllerInfo>,
    connectedDeviceName: String?,
    lastActivityLabel: String,
    targetTrack: TrackType,
    armLiveRecord: Boolean,
    onRefreshDevices: () -> Unit,
    onConnectDevice: (Int) -> Unit,
    onDisconnectDevice: () -> Unit,
    onSelectTargetTrack: (TrackType) -> Unit,
    onSetArmLiveRecord: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("midi_hardware_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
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
                    Icon(Icons.Rounded.Piano, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = StudioStrings.midiHardwareTitle(lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = StudioStrings.midiHardwareSubtitle(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRefreshDevices,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("midi_scan_btn"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(StudioStrings.midiScanBtn(lang))
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (!midiSupported) {
                            if (lang == AppLanguage.FR) "API MIDI matériel non disponible sur cet appareil"
                            else "Hardware MIDI feature unavailable on this device"
                        } else if (connectedDeviceName != null) {
                            "${StudioStrings.midiConnected(lang)}: $connectedDeviceName"
                        } else {
                            StudioStrings.midiDisconnected(lang)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = lastActivityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (devices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    devices.forEach { dev ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = if (dev.isBluetooth) Icons.Rounded.Bluetooth else Icons.Rounded.Usb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text(dev.manufacturer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                FilterChip(
                                    selected = dev.connected,
                                    onClick = { if (dev.connected) onDisconnectDevice() else onConnectDevice(dev.id) },
                                    label = {
                                        Text(
                                            if (dev.connected) {
                                                if (lang == AppLanguage.FR) "Connecté" else "Connected"
                                            } else {
                                                if (lang == AppLanguage.FR) "Connecter" else "Connect"
                                            }
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = StudioStrings.midiTargetTrackLabel(lang),
                style = MaterialTheme.typography.labelMedium,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    TrackType.MAIN_MELODY,
                    TrackType.MAIN_BASS,
                    TrackType.CHORDS,
                    TrackType.ARPEGGIATOR,
                    TrackType.ATMOSPHERIC_PADS,
                ).forEach { track ->
                    FilterChip(
                        selected = targetTrack == track,
                        onClick = { onSelectTargetTrack(track) },
                        label = { Text(track.displayName) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = StudioStrings.midiArmLiveRecordLabel(lang),
                    style = MaterialTheme.typography.labelMedium,
                )
                Switch(
                    checked = armLiveRecord,
                    onCheckedChange = onSetArmLiveRecord,
                    modifier = Modifier.testTag("midi_arm_record_switch"),
                )
            }
        }
    }
}
