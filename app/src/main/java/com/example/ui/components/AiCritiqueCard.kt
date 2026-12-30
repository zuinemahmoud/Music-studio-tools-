package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.ai.CritiqueFixId
import com.example.domain.ai.CritiqueReport
import com.example.domain.ai.CritiqueSeverity
import com.example.domain.ai.GenreCritiqueProfile
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.StatusErrorDark
import com.example.ui.theme.StatusSuccessDark
import com.example.ui.theme.StatusWarningDark

@Composable
fun AiCritiqueCard(
    report: CritiqueReport,
    onApplyFix: (CritiqueFixId) -> Unit,
    onApplySafeBatch: () -> Unit,
    modifier: Modifier = Modifier,
    selectedProfile: GenreCritiqueProfile = GenreCritiqueProfile.AUTO,
    onSelectProfile: (GenreCritiqueProfile) -> Unit = {},
) {
    val lang = LocalAppLanguage.current
    val scoreColor = when {
        report.healthScore >= 85 -> StatusSuccessDark
        report.healthScore >= 60 -> StatusWarningDark
        else -> StatusErrorDark
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_critique_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = StudioStrings.critiqueTitle(lang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = StudioStrings.critiqueSubtitle(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scoreColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "${report.healthScore}/100",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = scoreColor,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${StudioStrings.critiqueScoreLabel(lang)}: ${report.healthScore}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { (report.healthScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = scoreColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }

            // Genre target profile selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (lang == AppLanguage.FR) "Profil cible : ${selectedProfile.labelFr} (${selectedProfile.targetLufs} LUFS)"
                    else "Target profile: ${selectedProfile.labelEn} (${selectedProfile.targetLufs} LUFS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GenreCritiqueProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = selectedProfile == profile,
                            onClick = { onSelectProfile(profile) },
                            label = {
                                Text(
                                    text = if (lang == AppLanguage.FR) profile.labelFr else profile.labelEn,
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("critique_profile_${profile.name.lowercase()}"),
                        )
                    }
                }
            }

            if (report.issues.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusSuccessDark.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = StatusSuccessDark,
                        )
                        Text(
                            text = StudioStrings.critiqueHealthy(lang),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                Button(
                    onClick = onApplySafeBatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("critique_apply_batch_button"),
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${StudioStrings.critiqueApplyAll(lang)} (${report.issues.count { it.safeForBatch }})")
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.issues.forEach { issue ->
                        val (sevColor, sevIcon) = when (issue.severity) {
                            CritiqueSeverity.CRITICAL -> StatusErrorDark to Icons.Rounded.ErrorOutline
                            CritiqueSeverity.WARNING -> StatusWarningDark to Icons.Rounded.WarningAmber
                            CritiqueSeverity.INFO -> MaterialTheme.colorScheme.tertiary to Icons.Rounded.Info
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = sevIcon,
                                    contentDescription = issue.severity.name,
                                    tint = sevColor,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (lang == AppLanguage.FR) issue.titleFr else issue.titleEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (lang == AppLanguage.FR) issue.detailFr else issue.detailEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onApplyFix(issue.fixId) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("critique_fix_${issue.fixId.name.lowercase()}"),
                                ) {
                                    Text(StudioStrings.critiqueApplyFix(lang))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
