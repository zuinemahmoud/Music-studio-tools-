package com.example.ui.screens.workspace

import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.domain.audio.AudioFileDecoder
import com.example.domain.audio.FreesoundSampleResult
import com.example.domain.model.AudioSampleItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun SampleLibrarySection(
    samples: List<AudioSampleItem>,
    onImportSampleUri: (Uri) -> Unit,
    onUpdateSample: (AudioSampleItem) -> Unit,
    onDeleteSample: (String) -> Unit,
    onError: (String) -> Unit = {},
    freesoundKeyConfigured: Boolean = false,
    freesoundResults: List<FreesoundSampleResult> = emptyList(),
    freesoundSearching: Boolean = false,
    freesoundStatus: String? = null,
    sampleCacheSizeBytes: Long = 0L,
    onSaveFreesoundKey: (String) -> Unit = {},
    onSearchFreesound: (String, String) -> Unit = { _, _ -> },
    onCacheFreesoundSample: (FreesoundSampleResult) -> Unit = {},
    onClearSampleCache: () -> Unit = {},
    onAssignSampleToVoice: (AudioSampleItem, com.example.domain.model.DrumVoice) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var previewJob by remember { mutableStateOf<Job?>(null) }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        playingId = null
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    fun playSamplePreview(sample: AudioSampleItem) {
        if (playingId == sample.id) {
            stopPreview()
            return
        }
        stopPreview()
        playingId = sample.id
        previewJob = scope.launch(Dispatchers.IO) {
            var track: AudioTrack? = null
            try {
                val uri = Uri.parse(sample.uriString)
                val decoded = AudioFileDecoder.decodeUriToMonoPcm(context, uri, maxDurationSec = 15.0)
                    .getOrElse { err ->
                        onError("Cannot preview sample (URI permission may have expired): ${err.message}")
                        return@launch
                    }
                val total = decoded.pcmMono.size
                if (total < 64) return@launch
                val startIdx = (total * sample.trimStartFraction.coerceIn(0f, 0.95f)).toInt()
                val endIdx = (total * sample.trimEndFraction.coerceIn(sample.trimStartFraction + 0.05f, 1f)).toInt()
                    .coerceAtLeast(startIdx + 1)
                val slice = decoded.pcmMono.copyOfRange(startIdx, endIdx)
                val sr = decoded.sampleRate.coerceIn(8000, 48000)

                val minBuf = AudioTrack.getMinBufferSize(
                    sr,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(2048)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, slice.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(slice, 0, slice.size)
                track.play()
                val durationMs = ((slice.size.toDouble() / sr) * 1000.0).toLong().coerceAtLeast(100L)
                var elapsed = 0L
                while (isActive && elapsed < durationMs) {
                    kotlinx.coroutines.delay(50L)
                    elapsed += 50L
                }
            } catch (e: Exception) {
                onError("Preview error: ${e.message ?: "unknown"}")
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
                if (playingId == sample.id) playingId = null
            }
        }
    }

    val samplePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            onImportSampleUri(uri)
        }
    }

    val filtered = remember(samples, searchQuery, favoritesOnly) {
        val q = searchQuery.trim().lowercase()
        samples.filter { s ->
            val favOk = !favoritesOnly || s.isFavorite
            val searchOk = q.isEmpty() ||
                s.name.lowercase().contains(q) ||
                s.tags.any { it.lowercase().contains(q) } ||
                (s.musicalKey?.lowercase()?.contains(q) == true) ||
                (s.bpm?.toString()?.contains(q) == true)
            favOk && searchOk
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Persistent Sample Library (SAF + Room)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Imports audio files (WAV, AIFF, FLAC, MP3, OGG per device codecs) via Android Storage Access Framework with persistent read permission. Original files are never modified; trim, BPM, key, and tags are saved non-destructively.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { samplePicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.testTag("import_sample_button"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import Audio Sample")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        label = { Text("Search name, tag, BPM, key") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sample_search_input"),
                    )
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Favs") },
                        leadingIcon = {
                            Icon(
                                if (favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("sample_fav_filter"),
                    )
                }
            }
        }

        // Legal Online Catalog (Official Freesound API v2 + Offline Cache)
        var fsTokenDraft by remember { mutableStateOf("") }
        var fsQuery by remember { mutableStateOf("deep house drum loop") }
        var fsLicense by remember { mutableStateOf("CC0") }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Online Catalog (Freesound API v2)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Cache: ${sampleCacheSizeBytes / 1024} KB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Optional legal sample search preserving CC0 / CC-BY attribution metadata. Previews cache privately inside app storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = fsTokenDraft,
                        onValueChange = { fsTokenDraft = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(if (freesoundKeyConfigured) "Token saved (paste to replace)" else "Freesound API token") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = {
                        onSaveFreesoundKey(fsTokenDraft)
                        fsTokenDraft = ""
                    }) { Text("Save") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = fsQuery,
                        onValueChange = { fsQuery = it },
                        singleLine = true,
                        label = { Text("Search query (drums, pad, bass)") },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onSearchFreesound(fsQuery, fsLicense) },
                        enabled = !freesoundSearching,
                    ) { Text(if (freesoundSearching) "..." else "Search") }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("CC0", "ATTRIBUTION", "ALL").forEach { lic ->
                        FilterChip(
                            selected = fsLicense == lic,
                            onClick = { fsLicense = lic },
                            label = { Text(lic) },
                        )
                    }
                    if (sampleCacheSizeBytes > 0L) {
                        OutlinedButton(onClick = onClearSampleCache) {
                            Text("Clear Cache")
                        }
                    }
                }
                freesoundStatus?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                freesoundResults.take(8).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "by ${item.author} • ${item.license} • ${"%.1f".format(item.durationSec)}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.commercialAllowed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(onClick = { onCacheFreesoundSample(item) }) {
                                Text("Cache")
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Text(
                if (samples.isEmpty()) {
                    "No external samples imported yet. 13 built-in analog DSP drum & synth voices are active."
                } else {
                    "No samples match the current search/filter."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            filtered.forEach { smp ->
                var expanded by remember(smp.id) { mutableStateOf(false) }
                var tagDraft by remember(smp.id, smp.tags) { mutableStateOf(smp.tags.joinToString(", ")) }
                var bpmDraft by remember(smp.id, smp.bpm) { mutableStateOf(smp.bpm?.toString().orEmpty()) }
                var keyDraft by remember(smp.id, smp.musicalKey) { mutableStateOf(smp.musicalKey.orEmpty()) }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(smp.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val metaParts = buildList {
                                    add(smp.mimeType)
                                    if (smp.durationMs > 0L) add("${"%.1f".format(smp.durationMs / 1000f)}s")
                                    else if (smp.sizeBytes > 0L) add("${smp.sizeBytes / 1024} KB")
                                    smp.bpm?.let { add("$it BPM") }
                                    smp.musicalKey?.takeIf { it.isNotBlank() }?.let { add(it) }
                                }
                                Text(
                                    metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (smp.license.isNotBlank() || !smp.author.isNullOrBlank() || smp.isCachedOffline) {
                                    val prov = buildList {
                                        if (smp.source.isNotBlank()) add(smp.source)
                                        smp.author?.takeIf { it.isNotBlank() }?.let { add("by $it") }
                                        if (smp.license.isNotBlank()) add(smp.license)
                                        if (smp.attributionRequired) add("Attribution Req")
                                        if (smp.isCachedOffline) add("Cached")
                                    }.joinToString(" • ")
                                    Text(
                                        prov,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (smp.commercialAllowed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { playSamplePreview(smp) },
                                modifier = Modifier.testTag("sample_play_${smp.id}"),
                            ) {
                                Icon(
                                    if (playingId == smp.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playingId == smp.id) "Stop preview" else "Preview sample",
                                    tint = if (playingId == smp.id) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { onUpdateSample(smp.copy(isFavorite = !smp.isFavorite)) },
                            ) {
                                Icon(
                                    if (smp.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = if (smp.isFavorite) "Remove favorite" else "Add favorite",
                                    tint = if (smp.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (playingId == smp.id) stopPreview()
                                    onDeleteSample(smp.id)
                                },
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove reference")
                            }
                        }

                        // Waveform Preview with non-destructive Trim Window overlay
                        val activeColor = MaterialTheme.colorScheme.primary
                        val mutedColor = MaterialTheme.colorScheme.outlineVariant
                        val trimBg = MaterialTheme.colorScheme.surfaceContainerHigh
                        val peaks = smp.waveformPeaks
                        if (peaks.isNotEmpty()) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                            ) {
                                drawRoundRect(color = trimBg, cornerRadius = CornerRadius(8f, 8f))
                                val barW = (size.width / peaks.size).coerceAtLeast(2f)
                                peaks.forEachIndexed { idx, amp ->
                                    val frac = idx.toFloat() / peaks.size
                                    val inTrim = frac in smp.trimStartFraction..smp.trimEndFraction
                                    val barH = (amp * size.height * 0.85f).coerceAtLeast(4f)
                                    drawRoundRect(
                                        color = if (inTrim) activeColor else mutedColor,
                                        topLeft = Offset(idx * barW + 1f, (size.height - barH) / 2f),
                                        size = Size((barW - 2f).coerceAtLeast(1.5f), barH),
                                        cornerRadius = CornerRadius(3f, 3f),
                                    )
                                }
                            }
                        }

                        // Quick Drum Pad Assignment
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Assign Pad:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            listOf(
                                com.example.domain.model.DrumVoice.KICK,
                                com.example.domain.model.DrumVoice.SNARE,
                                com.example.domain.model.DrumVoice.HI_HAT,
                                com.example.domain.model.DrumVoice.CLAP,
                                com.example.domain.model.DrumVoice.PERC,
                            ).forEach { voice ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onAssignSampleToVoice(smp, voice) },
                                    label = { Text(voice.name, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (smp.tags.isNotEmpty()) {
                                Text(
                                    smp.tags.joinToString(" • ") { "#$it" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            OutlinedButton(onClick = { expanded = !expanded }) {
                                Text(if (expanded) "Hide Edit" else "Trim & Meta")
                            }
                        }

                        if (expanded) {
                            Text(
                                "Trim Start: ${(smp.trimStartFraction * 100).toInt()}%  |  Trim End: ${(smp.trimEndFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = smp.trimStartFraction,
                                onValueChange = { start ->
                                    val clamped = start.coerceIn(0f, (smp.trimEndFraction - 0.05f).coerceAtLeast(0f))
                                    onUpdateSample(smp.copy(trimStartFraction = clamped))
                                },
                                valueRange = 0f..0.95f,
                            )
                            Slider(
                                value = smp.trimEndFraction,
                                onValueChange = { end ->
                                    val clamped = end.coerceIn((smp.trimStartFraction + 0.05f).coerceAtMost(1f), 1f)
                                    onUpdateSample(smp.copy(trimEndFraction = clamped))
                                },
                                valueRange = 0.05f..1f,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = bpmDraft,
                                    onValueChange = { bpmDraft = it.filter { ch -> ch.isDigit() }.take(3) },
                                    singleLine = true,
                                    label = { Text("BPM") },
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = keyDraft,
                                    onValueChange = { keyDraft = it.take(16) },
                                    singleLine = true,
                                    label = { Text("Key (e.g. F#m)") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedTextField(
                                value = tagDraft,
                                onValueChange = { tagDraft = it },
                                singleLine = true,
                                label = { Text("Tags (comma separated)") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    val parsedBpm = bpmDraft.toIntOrNull()?.coerceIn(40, 240)
                                    val parsedTags = tagDraft.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                    onUpdateSample(
                                        smp.copy(
                                            bpm = parsedBpm,
                                            musicalKey = keyDraft.trim().ifBlank { null },
                                            tags = parsedTags,
                                        )
                                    )
                                    expanded = false
                                },
                            ) {
                                Text("Save Metadata")
                            }
                        }
                    }
                }
            }
        }
    }
}
