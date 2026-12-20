package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CanvasPreset
import com.example.ui.theme.DangerRose
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.SelectionCyan
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.PromptGenUiState

private val StarterPrompts = listOf(
    "Cyber bot waving through neon rings with hyped intro text",
    "Space cat chasing stars with camera shake and glitch title",
    "Ghost sneaking into a retro arcade with bouncy captions",
    "Fast 3-beat workout motivation promo with bold arrows"
)

@Composable
fun PromptToVideoDialog(
    currentPreset: CanvasPreset,
    promptState: PromptGenUiState,
    onGenerate: (prompt: String, preset: CanvasPreset, sceneCount: Int) -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var promptText by remember { mutableStateOf("") }
    var preset by remember {
        mutableStateOf(
            if (currentPreset == CanvasPreset.CUSTOM) CanvasPreset.VERTICAL else currentPreset
        )
    }
    var sceneCount by remember { mutableIntStateOf(3) }

    val isGenerating = promptState is PromptGenUiState.Generating

    AlertDialog(
        onDismissRequest = {
            if (!isGenerating) {
                onReset()
                onDismiss()
            }
        },
        containerColor = StudioSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonGreen)
                Text(
                    "Prompt to Video",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            when (promptState) {
                is PromptGenUiState.Generating -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = NeonGreen,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = promptState.statusText,
                            style = MaterialTheme.typography.titleSmall,
                            color = NeonGreen
                        )
                        Text(
                            text = "Composing scenes, characters, keyframes, kinetic captions & camera moves…",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (promptState is PromptGenUiState.Error) {
                            Surface(
                                color = DangerRose.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, DangerRose.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = DangerRose,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = promptState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DangerRose
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            placeholder = {
                                Text(
                                    "Describe your video idea…",
                                    color = TextMuted
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonGreen,
                                unfocusedBorderColor = StudioHairline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_video_input")
                        )

                        Text(
                            "TRY AN IDEA",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StarterPrompts.forEach { sample ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, StudioHairline, RoundedCornerShape(10.dp))
                                        .clickable { promptText = sample },
                                    color = StudioSurfaceElevated
                                ) {
                                    Text(
                                        text = sample.take(28) + "…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SelectionCyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ratio:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            listOf(CanvasPreset.VERTICAL, CanvasPreset.LANDSCAPE, CanvasPreset.SQUARE).forEach { p ->
                                FilterChip(
                                    selected = preset == p,
                                    onClick = { preset = p },
                                    label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonGreen.copy(alpha = 0.2f),
                                        selectedLabelColor = NeonGreen
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Scenes:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            listOf(2, 3, 4).forEach { count ->
                                FilterChip(
                                    selected = sceneCount == count,
                                    onClick = { sceneCount = count },
                                    label = { Text("$count", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SelectionCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = SelectionCyan
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isGenerating) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = DangerRose)
                }
            } else {
                Button(
                    onClick = {
                        val trimmed = promptText.trim()
                        if (trimmed.isNotEmpty()) {
                            onGenerate(trimmed, preset, sceneCount)
                        }
                    },
                    enabled = promptText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = OnNeonDark,
                        disabledContainerColor = StudioSurfaceElevated,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier.testTag("prompt_generate_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate")
                }
            }
        },
        dismissButton = {
            if (!isGenerating) {
                TextButton(onClick = {
                    onReset()
                    onDismiss()
                }) {
                    Text("Close", color = TextSecondary)
                }
            }
        }
    )
}
