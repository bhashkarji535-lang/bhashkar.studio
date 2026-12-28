package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AstraMode
import com.example.model.PromptSuggestion
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraViolet

private val DEFAULT_SUGGESTIONS = listOf(
    PromptSuggestion(
        title = "⚡ Fast Reply: Black Holes",
        subtitle = "Instant concise 30-second breakdown",
        prompt = "Explain how black holes form in 3 short, fascinating bullet points.",
        mode = AstraMode.FAST_REPLY
    ),
    PromptSuggestion(
        title = "🔬 Research: AI Agents 2026",
        subtitle = "Full dossier with findings and trends",
        prompt = "Conduct deep research on the evolution and architecture of autonomous AI agents.",
        mode = AstraMode.FAST_RESEARCH
    ),
    PromptSuggestion(
        title = "⚡ Fast Reply: Hindi / Hinglish",
        subtitle = "क्वांटम कंप्यूटिंग सरल भाषा में",
        prompt = "Quantum computing kya hai? Aasan bhasha mein samjhao.",
        mode = AstraMode.FAST_REPLY
    ),
    PromptSuggestion(
        title = "🔬 Research: Solid-State Batteries",
        subtitle = "Comparative market & chemistry analysis",
        prompt = "Perform comprehensive research on solid-state battery technology vs lithium-ion.",
        mode = AstraMode.FAST_RESEARCH
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyChatSuggestions(
    currentMode: AstraMode,
    onSelectMode: (AstraMode) -> Unit,
    onSelectPrompt: (String, AstraMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .testTag("empty_chat_view"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Glowing Hero Icon
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(AstraCyan.copy(alpha = 0.9f), AstraViolet.copy(alpha = 0.6f), Color.Transparent)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(AstraCyan, AstraViolet))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Welcome to Astra AI",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Direct Gemini AI with Fast Reply & Structured Fast Research",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Mode chips
        FlowRow(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            AstraMode.entries.forEach { mode ->
                val isSelected = mode == currentMode
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectMode(mode) },
                    label = {
                        Text(
                            text = mode.shortName,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        val icon = when (mode) {
                            AstraMode.FAST_REPLY -> Icons.Default.Bolt
                            AstraMode.FAST_RESEARCH -> Icons.Default.Search
                            AstraMode.GENERAL -> Icons.Default.Chat
                            AstraMode.CODE_STUDIO -> Icons.Default.Code
                            AstraMode.DEEP_THINK -> Icons.Default.Psychology
                            AstraMode.CREATIVE -> Icons.Default.AutoAwesome
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("mode_chip_${mode.name}")
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Starter Cards
        Text(
            text = "Instant Queries & Deep Research",
            style = MaterialTheme.typography.labelMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier
                .align(Alignment.Start)
                .padding(bottom = 10.dp)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DEFAULT_SUGGESTIONS.forEachIndexed { index, suggestion ->
                val isResearch = suggestion.mode == AstraMode.FAST_RESEARCH
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = 1.dp,
                            color = if (isResearch) AstraViolet.copy(alpha = 0.35f) else AstraCyan.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectPrompt(suggestion.prompt, suggestion.mode) }
                        .testTag("suggestion_card_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isResearch) AstraViolet.copy(alpha = 0.18f) else AstraCyan.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isResearch) Icons.Default.Search else Icons.Default.Bolt,
                                contentDescription = null,
                                tint = if (isResearch) AstraViolet else AstraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = suggestion.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = suggestion.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
