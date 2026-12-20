package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AnimationMath
import com.example.engine.ExportFormat
import com.example.model.CanvasPreset
import com.example.model.StudioProject
import com.example.ui.theme.DangerRose
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.SelectionCyan
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ExportUiState
import java.io.File

@Composable
fun CanvasSizeDialog(
    currentPreset: CanvasPreset,
    currentW: Int,
    currentH: Int,
    onApply: (CanvasPreset, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var preset by remember { mutableStateOf(currentPreset) }
    var customW by remember { mutableStateOf(currentW.toString()) }
    var customH by remember { mutableStateOf(currentH.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Canvas Size", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(CanvasPreset.VERTICAL, CanvasPreset.LANDSCAPE, CanvasPreset.SQUARE).forEach { p ->
                        val sel = preset == p
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.4.dp, if (sel) NeonGreen else StudioHairline, RoundedCornerShape(12.dp))
                                .clickable {
                                    preset = p
                                    customW = p.width.toString()
                                    customH = p.height.toString()
                                },
                            color = if (sel) NeonGreen.copy(alpha = 0.14f) else StudioSurfaceElevated
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(p.label, style = MaterialTheme.typography.titleSmall, color = if (sel) NeonGreen else TextPrimary)
                                Text("${p.width}×${p.height}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customW,
                        onValueChange = {
                            customW = it.filter { c -> c.isDigit() }.take(4)
                            preset = CanvasPreset.CUSTOM
                        },
                        label = { Text("Width") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen, unfocusedBorderColor = StudioHairline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customH,
                        onValueChange = {
                            customH = it.filter { c -> c.isDigit() }.take(4)
                            preset = CanvasPreset.CUSTOM
                        },
                        label = { Text("Height") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen, unfocusedBorderColor = StudioHairline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = customW.toIntOrNull() ?: preset.width
                    val h = customH.toIntOrNull() ?: preset.height
                    onApply(preset, w, h)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = OnNeonDark),
                modifier = Modifier.testTag("apply_canvas_size_btn")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun ProjectsDialog(
    activeProject: StudioProject,
    projects: List<StudioProject>,
    onOpen: (String) -> Unit,
    onCreateNew: (String, CanvasPreset) -> Unit,
    onDelete: (String) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onDismiss: () -> Unit
) {
    var newTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Projects & .JSON", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.weight(1f).testTag("export_json_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save .json", style = MaterialTheme.typography.labelSmall, color = NeonGreen)
                    }
                    OutlinedButton(
                        onClick = onImportJson,
                        modifier = Modifier.weight(1f).testTag("import_json_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = SelectionCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Load .json", style = MaterialTheme.typography.labelSmall, color = SelectionCyan)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        placeholder = { Text("New project title", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen, unfocusedBorderColor = StudioHairline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            onCreateNew(newTitle.trim().ifBlank { "Studio Cut" }, activeProject.canvasPreset)
                            newTitle = ""
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create project", tint = NeonGreen)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(projects, key = { it.id }) { proj ->
                        val isCurrent = proj.id == activeProject.id
                        Surface(
                            color = if (isCurrent) NeonGreen.copy(alpha = 0.12f) else StudioSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isCurrent) NeonGreen else StudioHairline, RoundedCornerShape(10.dp))
                                .clickable {
                                    onOpen(proj.id)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleSmall, color = if (isCurrent) NeonGreen else TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${proj.canvasPreset.label} • ${proj.scenes.size} scenes • ${AnimationMath.formatTimecode(proj.totalDurationSec)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                if (projects.size > 1) {
                                    IconButton(onClick = { onDelete(proj.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = DangerRose, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

@Composable
fun ExportVideoDialog(
    project: StudioProject,
    exportState: ExportUiState,
    onStartExport: (ExportFormat, Int, Float) -> Unit,
    onCancelExport: () -> Unit,
    onSaveAs: (File, ExportFormat) -> Unit,
    onShare: (File, ExportFormat) -> Unit,
    onDismiss: () -> Unit
) {
    var format by remember { mutableStateOf(ExportFormat.WEBM) }
    var fps by remember { mutableIntStateOf(24) }
    var scale by remember { mutableFloatStateOf(0.75f) }

    val outW = ((project.canvasWidth * scale).toInt() / 2) * 2
    val outH = ((project.canvasHeight * scale).toInt() / 2) * 2

    AlertDialog(
        onDismissRequest = {
            if (exportState !is ExportUiState.Encoding) onDismiss()
        },
        containerColor = StudioSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.VideoFile, contentDescription = null, tint = NeonGreen)
                Text("Export Video", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            when (exportState) {
                is ExportUiState.Idle -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "On-device encoding • Zero backend • ${AnimationMath.formatTimecode(project.totalDurationSec)} total",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportFormat.entries.forEach { f ->
                                FilterChip(
                                    selected = format == f,
                                    onClick = { format = f },
                                    label = { Text(f.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonGreen.copy(alpha = 0.2f), selectedLabelColor = NeonGreen)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(24, 30).forEach { rate ->
                                FilterChip(
                                    selected = fps == rate,
                                    onClick = { fps = rate },
                                    label = { Text("$rate FPS", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SelectionCyan.copy(alpha = 0.2f), selectedLabelColor = SelectionCyan)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.5f to "Draft", 0.75f to "HD", 1.0f to "Full").forEach { (sc, lbl) ->
                                FilterChip(
                                    selected = scale == sc,
                                    onClick = { scale = sc },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonGreen.copy(alpha = 0.16f), selectedLabelColor = NeonGreen)
                                )
                            }
                        }
                        Text("Output: ${outW}×${outH} • ${format.ext.uppercase()} @ ${fps}fps", style = MaterialTheme.typography.labelSmall, color = NeonGreen)
                        if (project.audioTrack != null) {
                            Text("Note: Preview plays local audio live; video export renders visual animation frames cleanly.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
                is ExportUiState.Encoding -> {
                    val pct = (exportState.frame.toFloat() / exportState.total.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Rendering ${exportState.format.label}…", style = MaterialTheme.typography.titleSmall, color = NeonGreen)
                        LinearProgressIndicator(
                            progress = { pct },
                            color = NeonGreen,
                            trackColor = StudioSurfaceHigh,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(exportState.sceneName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("${exportState.frame}/${exportState.total} (${(pct * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = NeonGreen)
                        }
                    }
                }
                is ExportUiState.Success -> {
                    val res = exportState.result
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen)
                            Text("Export Complete!", style = MaterialTheme.typography.titleSmall, color = NeonGreen)
                        }
                        Text("${res.frameCount} frames • ${res.file.length() / 1024} KB • ${res.formatUsed.label}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        res.fallbackNote?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = SelectionCyan)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onSaveAs(res.file, res.formatUsed) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = OnNeonDark),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save")
                            }
                            OutlinedButton(
                                onClick = { onShare(res.file, res.formatUsed) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = SelectionCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share", color = SelectionCyan)
                            }
                        }
                    }
                }
                is ExportUiState.Error -> {
                    Text("Export error: ${exportState.message}", style = MaterialTheme.typography.bodySmall, color = DangerRose)
                }
            }
        },
        confirmButton = {
            when (exportState) {
                is ExportUiState.Idle -> Button(
                    onClick = { onStartExport(format, fps, scale) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = OnNeonDark),
                    modifier = Modifier.testTag("start_export_btn")
                ) {
                    Text("Render .${format.ext}")
                }
                is ExportUiState.Encoding -> TextButton(onClick = onCancelExport) {
                    Text("Cancel", color = DangerRose)
                }
                else -> TextButton(onClick = onDismiss) {
                    Text("Done", color = NeonGreen)
                }
            }
        },
        dismissButton = {
            if (exportState is ExportUiState.Idle) {
                TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
            }
        }
    )
}

@Composable
fun StudioSettingsDialog(
    projectTitle: String,
    autoKeyframe: Boolean,
    showGuides: Boolean,
    onRenameProject: (String) -> Unit,
    onToggleAutoKf: () -> Unit,
    onToggleGuides: () -> Unit,
    onChangePin: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(projectTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Studio Settings", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Project Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen, unfocusedBorderColor = StudioHairline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Auto-Keyframe", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text("Dragging on stage sets keyframes", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(checked = autoKeyframe, onCheckedChange = { onToggleAutoKf() }, colors = SwitchDefaults.colors(checkedThumbColor = OnNeonDark, checkedTrackColor = NeonGreen))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Safe Guides", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text("Rule-of-thirds overlay while editing", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(checked = showGuides, onCheckedChange = { onToggleGuides() }, colors = SwitchDefaults.colors(checkedThumbColor = OnNeonDark, checkedTrackColor = NeonGreen))
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onChangePin()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Change Private PIN", color = NeonGreen)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRenameProject(title)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = OnNeonDark)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}
