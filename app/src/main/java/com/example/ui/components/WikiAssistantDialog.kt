package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.preferences.StudioPrefsState
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiSystemPromptTemplate
import com.example.domain.ai.AiTextQuickAction
import com.example.domain.wiki.StudioWikiRepository

@Composable
fun WikiAssistantDialog(
    prefs: StudioPrefsState,
    chatHistory: List<AiChatMessage>,
    streamingDraft: String,
    isBusy: Boolean,
    initialTabIndex: Int = 0,
    onSendChat: (String, Boolean) -> Unit,
    onRunQuickAction: (AiTextQuickAction, String) -> Unit,
    onCancelChat: () -> Unit,
    onClearHistory: () -> Unit,
    onSystemPromptChange: (String) -> Unit,
    onHistoryLimitChange: (Int) -> Unit,
    onToggleBidirectionalFallback: (Boolean) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember(initialTabIndex) { mutableStateOf(initialTabIndex.coerceIn(0, 1)) }
    var promptInput by remember { mutableStateOf("") }
    var wikiQuery by remember { mutableStateOf("") }
    var showPromptConfig by remember { mutableStateOf(false) }
    var systemDraft by remember(prefs.aiSystemPrompt) { mutableStateOf(prefs.aiSystemPrompt) }

    val matchingArticles = remember(wikiQuery) { StudioWikiRepository.searchArticles(wikiQuery) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .heightIn(max = 700.dp)
                .testTag("wiki_assistant_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            if (selectedTab == 0) Icons.Rounded.AutoAwesome else Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text("Assistant IA & Wiki Studio", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Mode ${prefs.routingMode.label} • Fallback ${if (prefs.autoFallbackLocalToCloud) "Actif" else "Manuel"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = { showPromptConfig = !showPromptConfig }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Réglages Prompt & Mémoire IA")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Assistant IA", "Wiki Interactif").forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            onClick = { selectedTab = idx },
                            selected = selectedTab == idx,
                            modifier = Modifier.testTag("wiki_tab_$idx"),
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                if (showPromptConfig) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Modèles de Rôle & Prompt Système", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AiSystemPromptTemplate.entries.forEach { tpl ->
                                    FilterChip(
                                        selected = systemDraft == tpl.prompt,
                                        onClick = {
                                            systemDraft = tpl.prompt
                                            onSystemPromptChange(tpl.prompt)
                                        },
                                        label = { Text(tpl.label) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = systemDraft,
                                onValueChange = { systemDraft = it },
                                label = { Text("Prompt système personnalisé") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Bascule auto Mode A ↔ B", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = prefs.autoFallbackLocalToCloud, onCheckedChange = onToggleBidirectionalFallback)
                            }
                            Text("Mémoire fenêtre : ${prefs.aiHistoryLimit} messages", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = prefs.aiHistoryLimit.toFloat(),
                                onValueChange = { onHistoryLimitChange(it.toInt()) },
                                valueRange = 4f..24f,
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = onOpenSettings) { Text("Config API / Scanner") }
                                FilledTonalButton(onClick = {
                                    onSystemPromptChange(systemDraft)
                                    showPromptConfig = false
                                }) {
                                    Text("Enregistrer")
                                }
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    // Assistant IA Chat + Streaming + Quick Actions
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AiTextQuickAction.entries.forEach { action ->
                            FilterChip(
                                selected = false,
                                onClick = { onRunQuickAction(action, promptInput) },
                                label = { Text(action.label, maxLines = 1) },
                                modifier = Modifier.testTag("ai_quick_text_${action.name.lowercase()}"),
                            )
                        }
                    }

                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 180.dp, max = 330.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (chatHistory.isEmpty() && streamingDraft.isBlank()) {
                                Text(
                                    "Posez une question sur votre morceau, demandez un accord, ou utilisez une Action Rapide ci-dessus (Résumer, Corriger, Traduire, Reformuler, Expliquer, Continuer).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                chatHistory.forEach { msg ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = if (msg.isUser) "Vous" else msg.sourceLabel.ifBlank { "Assistant IA" },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = msg.content,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                                if (streamingDraft.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("Réponse en cours...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text(streamingDraft, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            placeholder = { Text("Question musique, mix, paroles ou aide...") },
                            maxLines = 2,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_chat_input"),
                        )
                        if (isBusy) {
                            OutlinedButton(onClick = onCancelChat, contentPadding = PaddingValues(12.dp)) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Arrêter")
                            }
                        } else {
                            Button(
                                onClick = {
                                    if (promptInput.isNotBlank()) {
                                        onSendChat(promptInput, false)
                                        promptInput = ""
                                    }
                                },
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.testTag("ai_chat_send_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Envoyer")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = onClearHistory, enabled = chatHistory.isNotEmpty()) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Vider historique")
                        }
                        TextButton(onClick = onDismiss) { Text("Fermer") }
                    }
                } else {
                    // Interactive Wiki Tab
                    OutlinedTextField(
                        value = wikiQuery,
                        onValueChange = { wikiQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        label = { Text("Rechercher dans le Wiki (son, API, presets, export...)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wiki_search_input"),
                    )
                    if (wikiQuery.isNotBlank()) {
                        FilledTonalButton(
                            onClick = {
                                onSendChat(wikiQuery, true)
                                selectedTab = 0
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Demander à l'IA avec le contexte Wiki")
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        matchingArticles.forEach { art ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(art.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Text(art.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(art.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    art.steps.forEach { stepText ->
                                        Text("• $stepText", style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onDismiss()
                                            onNavigateRoute(art.targetRoute)
                                        },
                                        modifier = Modifier.align(Alignment.End),
                                    ) {
                                        Text(art.targetLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        if (matchingArticles.isEmpty()) {
                            Text(
                                "Aucun article exact trouvé. Appuyez sur « Demander à l'IA avec le contexte Wiki » ci-dessus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
