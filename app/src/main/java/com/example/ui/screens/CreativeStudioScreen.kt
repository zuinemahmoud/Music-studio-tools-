package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.creative.LyricsGenerator
import com.example.domain.creative.MusicScriptGenerator
import com.example.domain.creative.SvgCoverGenerator
import com.example.domain.model.CoverDesign
import com.example.domain.model.CoverStyle
import com.example.domain.model.LyricsDocument
import com.example.domain.model.MusicProject
import com.example.domain.model.MusicScriptBundle
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private enum class CreativeTab(val label: String) {
    LYRICS("Lyrics"),
    SCRIPTS("Scripts"),
    COVER_SVG("Cover SVG"),
}

@Composable
fun CreativeStudioScreen(
    project: MusicProject,
    activeLyrics: LyricsDocument?,
    savedLyrics: List<LyricsDocument>,
    activeCover: CoverDesign,
    scriptBundle: MusicScriptBundle,
    isGeneratingCreativeAi: Boolean = false,
    onGenerateLyrics: (language: String, topic: String, emotion: String, rhymeScheme: String, verses: Int, useAi: Boolean) -> Unit,
    onRegenerateLyricsSection: (String) -> Unit,
    onUpdateLyricsLine: (sectionId: String, lineIndex: Int, newText: String) -> Unit,
    onSaveLyrics: () -> Unit,
    onSelectSavedLyrics: (LyricsDocument) -> Unit,
    onRebuildScript: (subGenre: String, mood: String, negativePrompt: String, useAi: Boolean) -> Unit,
    onUpdateCover: (CoverDesign) -> Unit,
    onToggleCoverFavorite: () -> Unit = {},
    onExportCoverSvg: () -> Unit,
    onExportCoverPng: (Int) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(CreativeTab.LYRICS) }

    // Lyrics inputs
    var language by remember { mutableStateOf("Français") }
    var topic by remember { mutableStateOf("la lumière nocturne") }
    var emotion by remember { mutableStateOf("Hypnotic") }
    var rhymeScheme by remember { mutableStateOf("AABB") }
    var verseCount by remember { mutableStateOf(2) }
    var rhymeWord by remember { mutableStateOf("nuit") }
    val rhymeSuggestions = remember(rhymeWord, language) { LyricsGenerator.suggestRhymes(rhymeWord, language) }

    // Script inputs
    var subGenre by remember { mutableStateOf("Hypnotic Organic") }
    var scriptMood by remember { mutableStateOf("Hypnotic") }
    var negativePrompt by remember { mutableStateOf("harsh clipping, muddy sub, off-key leads, robotic flat velocities") }
    var scriptFormat by remember { mutableStateOf("Structured") }
    var useAiLyrics by remember { mutableStateOf(false) }
    var useAiScript by remember { mutableStateOf(false) }

    val coverPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onUpdateCover(activeCover.copy(backgroundPhotoUri = uri.toString()))
            onNotify("Attached background photo URI to cover design.")
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        onNotify("Copied $label to clipboard.")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Create Studio", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Offline Lyrics Generator • Multi-Format AI Scripts • Vector SVG Cover Designer",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    CreativeTab.entries.forEachIndexed { idx, t ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, CreativeTab.entries.size),
                            onClick = { tab = t },
                            selected = tab == t,
                            modifier = Modifier.testTag("creative_tab_${t.name.lowercase()}"),
                        ) {
                            Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        when (tab) {
            CreativeTab.LYRICS -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Lyrics Parameters (${LyricsGenerator.estimateSyllablesPerLine(project.bpm)})", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LyricsGenerator.supportedLanguages.forEach { lang ->
                                    FilterChip(
                                        selected = language == lang,
                                        onClick = { language = lang },
                                        label = { Text(lang) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = topic,
                                onValueChange = { topic = it },
                                label = { Text("Topic / Theme") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LyricsGenerator.emotions.forEach { em ->
                                    FilterChip(
                                        selected = emotion == em,
                                        onClick = { emotion = em },
                                        label = { Text(em) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LyricsGenerator.rhymeSchemes.forEach { scheme ->
                                    FilterChip(
                                        selected = rhymeScheme == scheme,
                                        onClick = { rhymeScheme = scheme },
                                        label = { Text(scheme) },
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text("Verses: $verseCount", style = MaterialTheme.typography.labelMedium)
                            }
                            Slider(
                                value = verseCount.toFloat(),
                                onValueChange = { verseCount = it.toInt() },
                                valueRange = 1f..4f,
                                steps = 2,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Use configured Custom AI API (fallback offline)", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                Switch(checked = useAiLyrics, onCheckedChange = { useAiLyrics = it })
                            }
                            Button(
                                onClick = { onGenerateLyrics(language, topic, emotion, rhymeScheme, verseCount, useAiLyrics) },
                                enabled = !isGeneratingCreativeAi,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("generate_lyrics_button"),
                            ) {
                                if (isGeneratingCreativeAi) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(if (useAiLyrics) "Generate Lyrics (AI / Fallback)" else "Generate Original Lyrics (Offline)")
                            }
                        }
                    }
                }

                // Rhyme finder
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = rhymeWord,
                                onValueChange = { rhymeWord = it },
                                label = { Text("Quick Rhyme Finder ($language)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "Rhymes: ${rhymeSuggestions.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                activeLyrics?.let { doc ->
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = onSaveLyrics) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save")
                            }
                            OutlinedButton(onClick = { copyToClipboard("Lyrics TXT", doc.toPlainText()) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy TXT")
                            }
                            OutlinedButton(onClick = { copyToClipboard("Lyrics Markdown", doc.toMarkdown()) }) {
                                Text("Copy MD")
                            }
                            OutlinedButton(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, doc.toPlainText())
                                }
                                context.startActivity(Intent.createChooser(send, "Share Lyrics"))
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }

                    items(doc.sections, key = { it.id }) { sec ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("[${sec.label}]", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    TextButton(onClick = { onRegenerateLyricsSection(sec.id) }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate section", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Regenerate")
                                    }
                                }
                                sec.lines.forEachIndexed { lineIdx, line ->
                                    OutlinedTextField(
                                        value = line,
                                        onValueChange = { onUpdateLyricsLine(sec.id, lineIdx, it) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = false,
                                        textStyle = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                if (savedLyrics.isNotEmpty()) {
                    item { Text("Saved Lyrics Library (${savedLyrics.size})", style = MaterialTheme.typography.titleMedium) }
                    items(savedLyrics, key = { it.id }) { lyr ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSavedLyrics(lyr) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(lyr.title, style = MaterialTheme.typography.titleSmall)
                                Text("${lyr.language} • ${lyr.emotion} • ${lyr.bpmTarget} BPM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            CreativeTab.SCRIPTS -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Multi-Format Music Script Generator", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MusicScriptGenerator.genrePresets.forEach { preset ->
                                    FilterChip(
                                        selected = subGenre == preset,
                                        onClick = { subGenre = preset },
                                        label = { Text(preset) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = scriptMood,
                                onValueChange = { scriptMood = it },
                                label = { Text("Mood / Atmosphere") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = negativePrompt,
                                onValueChange = { negativePrompt = it },
                                label = { Text("Negative Prompt (avoid)") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Refine prompt via Custom AI API", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                Switch(checked = useAiScript, onCheckedChange = { useAiScript = it })
                            }
                            Button(
                                onClick = { onRebuildScript(subGenre, scriptMood, negativePrompt, useAiScript) },
                                enabled = !isGeneratingCreativeAi,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rebuild_script_button"),
                            ) {
                                Text(if (useAiScript) "Generate & Refine Script" else "Generate Script Bundle")
                            }
                        }
                    }
                }

                item {
                    val formats = listOf("Simple", "Detailed", "Structured", "JSON (Validated)")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        formats.forEach { fmt ->
                            FilterChip(
                                selected = scriptFormat == fmt,
                                onClick = { scriptFormat = fmt },
                                label = { Text(fmt) },
                            )
                        }
                    }
                }

                item {
                    val contentText = when (scriptFormat) {
                        "Simple" -> scriptBundle.simplePrompt
                        "Detailed" -> scriptBundle.detailedPrompt
                        "JSON (Validated)" -> scriptBundle.musicalJson
                        else -> scriptBundle.structuredScript
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (scriptFormat == "JSON (Validated)") "Validated Executable Schema (Internal DSP)" else "External AI Prompt Format ($scriptFormat)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(contentText, style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { copyToClipboard(scriptFormat, contentText) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, contentText)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share Music Script"))
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share TXT")
                                }
                            }
                        }
                    }
                }
            }

            CreativeTab.COVER_SVG -> {
                item {
                    // Live vector preview card
                    CoverLivePreview(
                        design = activeCover,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(20.dp)),
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("SVG Vector Cover Editor", style = MaterialTheme.typography.titleMedium)
                                FilterChip(
                                    selected = activeCover.isFavorite,
                                    onClick = onToggleCoverFavorite,
                                    label = { Text(if (activeCover.isFavorite) "Favorite" else "Pin") },
                                    leadingIcon = {
                                        Icon(
                                            if (activeCover.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                            Text(
                                "Procedural SVG vector composer (NOT generative AI image synthesis). Optionally attach a local photo via zero-permission Android Photo Picker.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        coverPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("pick_cover_photo_button"),
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (activeCover.backgroundPhotoUri != null) "Change Photo" else "Attach Photo")
                                }
                                if (activeCover.backgroundPhotoUri != null) {
                                    TextButton(onClick = { onUpdateCover(activeCover.copy(backgroundPhotoUri = null)) }) {
                                        Text("Clear Photo")
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = activeCover.title,
                                onValueChange = { onUpdateCover(activeCover.copy(title = it)) },
                                label = { Text("Track Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = activeCover.artist,
                                    onValueChange = { onUpdateCover(activeCover.copy(artist = it)) },
                                    label = { Text("Artist") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = activeCover.subtitle,
                                    onValueChange = { onUpdateCover(activeCover.copy(subtitle = it)) },
                                    label = { Text("Subtitle") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text("Composition Style", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CoverStyle.entries.forEach { st ->
                                    FilterChip(
                                        selected = activeCover.style == st,
                                        onClick = { onUpdateCover(activeCover.copy(style = st)) },
                                        label = { Text(st.label) },
                                    )
                                }
                            }
                            Text("Color Palette", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SvgCoverGenerator.palettes.forEach { pal ->
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                runCatching { Color(android.graphics.Color.parseColor(pal.accent)) }
                                                    .getOrDefault(MaterialTheme.colorScheme.primary)
                                            )
                                            .border(
                                                width = if (activeCover.accentHex == pal.accent) 3.dp else 1.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape,
                                            )
                                            .clickable {
                                                onUpdateCover(
                                                    activeCover.copy(
                                                        bgStartHex = pal.bgStart,
                                                        bgEndHex = pal.bgEnd,
                                                        accentHex = pal.accent,
                                                        secondaryHex = pal.secondary,
                                                        textHex = pal.text,
                                                    )
                                                )
                                            },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onUpdateCover(activeCover.copy(seed = System.currentTimeMillis() % 99999L)) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New Variant")
                                }
                                Button(
                                    onClick = onExportCoverSvg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_cover_svg_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export .SVG")
                                }
                            }
                            Button(
                                onClick = { onExportCoverPng(3000) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_cover_png_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export PNG 3000 × 3000 px")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CoverLivePreview(design: CoverDesign, modifier: Modifier = Modifier) {
    val bgStart = remember(design.bgStartHex) { Color(runCatching { android.graphics.Color.parseColor(design.bgStartHex) }.getOrDefault(0xFF0B1020.toInt())) }
    val bgEnd = remember(design.bgEndHex) { Color(runCatching { android.graphics.Color.parseColor(design.bgEndHex) }.getOrDefault(0xFF14273E.toInt())) }
    val accent = remember(design.accentHex) { Color(runCatching { android.graphics.Color.parseColor(design.accentHex) }.getOrDefault(0xFF00E5FF.toInt())) }
    val secondary = remember(design.secondaryHex) { Color(runCatching { android.graphics.Color.parseColor(design.secondaryHex) }.getOrDefault(0xFFFFB300.toInt())) }
    val textColor = remember(design.textHex) { Color(runCatching { android.graphics.Color.parseColor(design.textHex) }.getOrDefault(0xFFFFFFFF.toInt())) }

    Box(
        modifier = modifier
            .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
            .border(1.dp, textColor.copy(alpha = 0.2f), RoundedCornerShape(20.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rng = Random(design.seed)
            when (design.style) {
                CoverStyle.HARMONIC_WAVES -> {
                    for (w in 0 until 7) {
                        val path = Path()
                        val yBase = size.height * (0.34f + w * 0.055f)
                        val amp = size.height * (0.045f + rng.nextFloat() * 0.05f)
                        val phase = rng.nextDouble() * PI * 2
                        val step = 18f
                        var x = 0f
                        while (x <= size.width) {
                            val y = (yBase + sin((x / size.width) * 8.0 + phase) * amp).toFloat()
                            if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                            x += step
                        }
                        drawPath(
                            path = path,
                            color = (if (w % 2 == 0) accent else secondary).copy(alpha = 0.3f + w * 0.08f),
                            style = Stroke(width = 3f + w * 0.8f, cap = StrokeCap.Round),
                        )
                    }
                }
                CoverStyle.ORBITAL_VINYL -> {
                    val center = Offset(size.width / 2f, size.height * 0.48f)
                    for (r in 1..12) {
                        drawCircle(
                            color = (if (r % 3 == 0) secondary else accent).copy(alpha = 0.2f + r * 0.04f),
                            radius = size.minDimension * (0.06f + r * 0.03f),
                            center = center,
                            style = Stroke(width = if (r % 3 == 0) 3.5f else 1.5f),
                        )
                    }
                    drawCircle(color = accent.copy(alpha = 0.85f), radius = size.minDimension * 0.065f, center = center)
                }
                else -> {
                    for (i in 0 until 7) {
                        val center = Offset(size.width * (0.2f + rng.nextFloat() * 0.6f), size.height * (0.2f + rng.nextFloat() * 0.55f))
                        val radius = size.minDimension * (0.09f + rng.nextFloat() * 0.16f)
                        drawCircle(
                            color = (if (i % 2 == 0) accent else secondary).copy(alpha = 0.18f),
                            radius = radius,
                            center = center,
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = design.artist.ifBlank { "MELODY LAB ARTIST" }.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = design.title.ifBlank { "Untitled Track" },
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (design.subtitle.isNotBlank()) {
                    Text(
                        text = design.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}
