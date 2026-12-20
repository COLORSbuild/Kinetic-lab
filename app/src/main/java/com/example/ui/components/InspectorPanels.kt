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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AnimationMath
import com.example.model.AudioTrack
import com.example.model.CameraMotion
import com.example.model.CaptionStyle
import com.example.model.CharacterKind
import com.example.model.CharacterPose
import com.example.model.EasingType
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.Scene
import com.example.model.ShapeKind
import com.example.model.TransitionType
import com.example.ui.theme.DangerRose
import com.example.ui.theme.KeyframeAmber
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

private val PaletteSwatches = listOf(
    0xFF00FF88L, 0xFF9BFF3BL, 0xFF00E5FFL, 0xFFFFFFFFL,
    0xFFFFC145L, 0xFFFF4D6DL, 0xFF9D7BFFL, 0xFF14211BL
)

private val SceneBgPresets = listOf(
    Pair(0xFF0E1D16L, 0xFF050907L),
    Pair(0xFF101926L, 0xFF06090FL),
    Pair(0xFF211226L, 0xFF09050BL),
    Pair(0xFF261710L, 0xFF0B0604L),
    Pair(0xFF1B1F1DL, 0xFF0B0D0CL),
    Pair(0xFF0A291DL, 0xFF020B08L)
)

@Composable
fun AddInspectorPanel(
    isDoodleMode: Boolean,
    brushColorHex: Long,
    brushWidthRatio: Float,
    onAddCharacter: (CharacterKind) -> Unit,
    onAddShape: (ShapeKind) -> Unit,
    onAddCaption: (CaptionStyle) -> Unit,
    onPickImage: () -> Unit,
    onToggleDoodle: (Boolean) -> Unit,
    onBrushChange: (Long?, Float?) -> Unit,
    onPromptVideo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // AI Prompt-to-Video Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, NeonGreen.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .clickable(onClick = onPromptVideo)
                .testTag("add_prompt_video_btn"),
            color = NeonGreen.copy(alpha = 0.14f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "PROMPT A FULL VIDEO",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonGreen
                )
            }
        }

        // Quick Action Row: Photo, Doodle, Caption
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAddTile(
                label = if (isDoodleMode) "Done Draw" else "Doodle",
                icon = Icons.Default.Brush,
                active = isDoodleMode,
                accent = SelectionCyan,
                onClick = { onToggleDoodle(!isDoodleMode) },
                modifier = Modifier.weight(1f).testTag("add_doodle_btn")
            )
            QuickAddTile(
                label = "Image",
                icon = Icons.Default.Image,
                active = false,
                accent = NeonGreen,
                onClick = onPickImage,
                modifier = Modifier.weight(1f).testTag("add_image_btn")
            )
            QuickAddTile(
                label = "Caption",
                icon = Icons.Default.TextFields,
                active = false,
                accent = KeyframeAmber,
                onClick = { onAddCaption(CaptionStyle.WORD_POP) },
                modifier = Modifier.weight(1f).testTag("add_caption_btn")
            )
        }

        if (isDoodleMode) {
            ColorSwatchRow(selected = brushColorHex, onSelect = { onBrushChange(it, null) })
            LabeledSlider(
                label = "Brush Size",
                valueText = "${(brushWidthRatio * 1000).toInt()}px",
                value = brushWidthRatio,
                range = 0.005f..0.036f,
                onValueChange = { onBrushChange(null, it) }
            )
        }

        SectionLabel("2D CHARACTERS")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CharacterKind.entries.forEach { kind ->
                StudioPillChip(label = kind.label, onClick = { onAddCharacter(kind) })
            }
        }

        SectionLabel("SHAPES & FX")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ShapeKind.entries.forEach { shape ->
                StudioPillChip(label = shape.label, onClick = { onAddShape(shape) })
            }
        }

        SectionLabel("KINETIC CAPTIONS")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CaptionStyle.entries.forEach { style ->
                StudioPillChip(label = style.label, accent = KeyframeAmber, onClick = { onAddCaption(style) })
            }
        }
    }
}

@Composable
fun SceneInspectorPanel(
    scene: Scene,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    canDelete: Boolean,
    onDurationChange: (Float) -> Unit,
    onBgChange: (Long, Long) -> Unit,
    onToggleGrid: () -> Unit,
    onTransitionChange: (TransitionType) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    onRename: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = scene.name,
                onValueChange = onRename,
                singleLine = true,
                label = { Text("Scene Name", style = MaterialTheme.typography.labelSmall) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonGreen,
                    unfocusedBorderColor = StudioHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onMove(-1) }, enabled = canMoveLeft) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move scene left", tint = if (canMoveLeft) TextPrimary else TextMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onMove(1) }, enabled = canMoveRight) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move scene right", tint = if (canMoveRight) TextPrimary else TextMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDuplicate) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate scene", tint = NeonGreen, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, enabled = canDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete scene", tint = if (canDelete) DangerRose else TextMuted, modifier = Modifier.size(18.dp))
            }
        }

        LabeledSlider(
            label = "Duration",
            valueText = "${String.format("%.1f", scene.durationSec)}s",
            value = scene.durationSec,
            range = 1.0f..12.0f,
            onValueChange = onDurationChange
        )

        SectionLabel("TRANSITION IN")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TransitionType.entries.forEach { t ->
                val selected = scene.transitionIn == t
                FilterChip(
                    selected = selected,
                    onClick = { onTransitionChange(t) },
                    label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonGreen.copy(alpha = 0.2f),
                        selectedLabelColor = NeonGreen
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("BACKDROP")
                SceneBgPresets.forEach { (start, end) ->
                    val selected = scene.bgColorHex == start
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(start))
                            .border(if (selected) 2.dp else 1.dp, if (selected) NeonGreen else StudioHairline, CircleShape)
                            .clickable { onBgChange(start, end) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Grid", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.width(6.dp))
                Switch(
                    checked = scene.showGrid,
                    onCheckedChange = { onToggleGrid() },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnNeonDark, checkedTrackColor = NeonGreen)
                )
            }
        }
    }
}

@Composable
fun LayerInspectorPanel(
    scene: Scene,
    selectedLayer: Layer?,
    localTimeSec: Float,
    onSelectLayer: (String) -> Unit,
    onUpdateLayer: ((Layer) -> Layer) -> Unit,
    onUpdatePose: (scale: Float?, rotation: Float?, opacity: Float?, easing: EasingType?) -> Unit,
    onAddKeyframe: () -> Unit,
    onDeleteKeyframe: (String) -> Unit,
    onReorderLayer: (Int) -> Unit,
    onDuplicateLayer: () -> Unit,
    onDeleteLayer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Layer Stack selector chips
        SectionLabel("LAYERS (${scene.layers.size})")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            scene.layers.asReversed().forEach { layer ->
                val isSelected = layer.id == selectedLayer?.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectLayer(layer.id) },
                    label = {
                        Text(
                            layer.name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SelectionCyan.copy(alpha = 0.2f),
                        selectedLabelColor = SelectionCyan
                    )
                )
            }
        }

        if (selectedLayer == null) {
            Text(
                "Tap a layer chip above or add a character, shape, doodle, image, or caption.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            return@Column
        }

        val pose = AnimationMath.evaluateLayerPose(selectedLayer, localTimeSec)

        // Action icons row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onUpdateLayer { it.copy(visible = !it.visible) } }) {
                    Icon(
                        if (selectedLayer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle visibility",
                        tint = if (selectedLayer.visible) NeonGreen else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { onUpdateLayer { it.copy(locked = !it.locked) } }) {
                    Icon(
                        if (selectedLayer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Toggle lock",
                        tint = if (selectedLayer.locked) KeyframeAmber else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { onReorderLayer(1) }) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Bring forward", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onReorderLayer(-1) }) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Send backward", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicateLayer) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate layer", tint = NeonGreen, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDeleteLayer) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete layer", tint = DangerRose, modifier = Modifier.size(18.dp))
                }
            }
            OutlinedButton(
                onClick = onAddKeyframe,
                border = androidx.compose.foundation.BorderStroke(1.dp, KeyframeAmber.copy(alpha = 0.7f)),
                modifier = Modifier.testTag("layer_add_kf_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = KeyframeAmber, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("KF", style = MaterialTheme.typography.labelSmall, color = KeyframeAmber)
            }
        }

        // Caption Text editor
        if (selectedLayer.type == LayerType.CAPTION) {
            OutlinedTextField(
                value = selectedLayer.captionText,
                onValueChange = { txt -> onUpdateLayer { it.copy(captionText = txt) } },
                singleLine = true,
                label = { Text("Caption Text", style = MaterialTheme.typography.labelSmall) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonGreen,
                    unfocusedBorderColor = StudioHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CaptionStyle.entries.forEach { st ->
                    FilterChip(
                        selected = selectedLayer.captionStyle == st,
                        onClick = { onUpdateLayer { it.copy(captionStyle = st) } },
                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KeyframeAmber.copy(alpha = 0.2f), selectedLabelColor = KeyframeAmber)
                    )
                }
            }
        }

        // Character pose picker
        if (selectedLayer.type == LayerType.CHARACTER) {
            SectionLabel("POSE")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CharacterPose.entries.forEach { p ->
                    FilterChip(
                        selected = selectedLayer.characterPose == p,
                        onClick = { onUpdateLayer { it.copy(characterPose = p) } },
                        label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonGreen.copy(alpha = 0.2f), selectedLabelColor = NeonGreen)
                    )
                }
            }
        }

        // Color & Glow
        if (selectedLayer.type != LayerType.IMAGE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ColorSwatchRow(selected = selectedLayer.colorHex, onSelect = { c -> onUpdateLayer { it.copy(colorHex = c) } })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Glow", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = selectedLayer.neonGlow,
                        onCheckedChange = { g -> onUpdateLayer { it.copy(neonGlow = g) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = OnNeonDark, checkedTrackColor = NeonGreen)
                    )
                }
            }
        }

        // Transform sliders (auto-creates/updates keyframe at playhead)
        LabeledSlider("Scale", "${String.format("%.2f", pose.scale)}×", pose.scale, 0.25f..3.0f) {
            onUpdatePose(it, null, null, null)
        }
        LabeledSlider("Rotate", "${pose.rotationDeg.toInt()}°", pose.rotationDeg, -180f..180f) {
            onUpdatePose(null, it, null, null)
        }
        LabeledSlider("Opacity", "${(pose.opacity * 100).toInt()}%", pose.opacity, 0f..1f) {
            onUpdatePose(null, null, it, null)
        }

        // Keyframe easing & list
        SectionLabel("KEYFRAMES (${selectedLayer.keyframes.size})")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            selectedLayer.keyframes.sortedBy { it.timeSec }.forEach { kf ->
                Surface(
                    color = StudioSurfaceHigh,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, KeyframeAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "◆ ${String.format("%.1f", kf.timeSec)}s • ${kf.easing.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = KeyframeAmber
                        )
                        IconButton(onClick = { onDeleteKeyframe(kf.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete keyframe", tint = TextMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CameraInspectorPanel(
    camera: CameraMotion,
    onUpdateCamera: ((CameraMotion) -> CameraMotion) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("CAMERA MOTION")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPillChip("Reset", onClick = { onUpdateCamera { CameraMotion() } })
                StudioPillChip("Push-In", accent = NeonGreen, onClick = { onUpdateCamera { CameraMotion(zoomStart = 1f, zoomEnd = 1.28f, shakeIntensity = 0.08f) } })
                StudioPillChip("Impact", accent = DangerRose, onClick = { onUpdateCamera { CameraMotion(zoomStart = 1.22f, zoomEnd = 1f, shakeIntensity = 0.55f) } })
            }
        }
        LabeledSlider("Zoom Start", "${String.format("%.2f", camera.zoomStart)}×", camera.zoomStart, 0.7f..2.2f) { v ->
            onUpdateCamera { it.copy(zoomStart = v) }
        }
        LabeledSlider("Zoom End", "${String.format("%.2f", camera.zoomEnd)}×", camera.zoomEnd, 0.7f..2.2f) { v ->
            onUpdateCamera { it.copy(zoomEnd = v) }
        }
        LabeledSlider("Pan X End", "${(camera.panXEnd * 100).toInt()}%", camera.panXEnd, -0.35f..0.35f) { v ->
            onUpdateCamera { it.copy(panXEnd = v) }
        }
        LabeledSlider("Pan Y End", "${(camera.panYEnd * 100).toInt()}%", camera.panYEnd, -0.35f..0.35f) { v ->
            onUpdateCamera { it.copy(panYEnd = v) }
        }
        LabeledSlider("Shake", "${(camera.shakeIntensity * 100).toInt()}%", camera.shakeIntensity, 0f..1f) { v ->
            onUpdateCamera { it.copy(shakeIntensity = v) }
        }
    }
}

@Composable
fun AudioInspectorPanel(
    audio: AudioTrack?,
    onPickAudio: () -> Unit,
    onUpdateAudio: ((AudioTrack) -> AudioTrack) -> Unit,
    onRemoveAudio: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (audio == null) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioHairline, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = SelectionCyan, modifier = Modifier.size(28.dp))
                    Text("No local audio track", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        "Attach an MP3, WAV, or M4A file from your device for synced timeline preview.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onPickAudio,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = OnNeonDark),
                        modifier = Modifier.testTag("audio_pick_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Local Audio")
                    }
                }
            }
        } else {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SelectionCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = SelectionCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(audio.displayName, style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onUpdateAudio { it.copy(muted = !it.muted) } }) {
                        Icon(
                            if (audio.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = "Mute audio",
                            tint = if (audio.muted) DangerRose else NeonGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onRemoveAudio) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove audio", tint = DangerRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
            LabeledSlider("Volume", "${(audio.volume * 100).toInt()}%", audio.volume, 0f..1f) { v ->
                onUpdateAudio { it.copy(volume = v) }
            }
            LabeledSlider("Start Offset", "${String.format("%.1f", audio.offsetSec)}s", audio.offsetSec, 0f..30f) { v ->
                onUpdateAudio { it.copy(offsetSec = v) }
            }
            OutlinedButton(onClick = onPickAudio, modifier = Modifier.fillMaxWidth()) {
                Text("Replace Audio Track", color = SelectionCyan)
            }
        }
    }
}

@Composable
private fun QuickAddTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (active) accent else StudioHairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (active) accent.copy(alpha = 0.18f) else StudioSurfaceElevated,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) accent else TextPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun StudioPillChip(
    label: String,
    accent: Color = NeonGreen,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, StudioHairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = TextMuted)
}

@Composable
private fun ColorSwatchRow(selected: Long, onSelect: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PaletteSwatches.forEach { hex ->
            val isSel = selected == hex
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(if (isSel) 2.2.dp else 1.dp, if (isSel) Color.White else StudioHairline, CircleShape)
                    .clickable { onSelect(hex) }
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = NeonGreen)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NeonGreen,
                activeTrackColor = NeonGreen,
                inactiveTrackColor = StudioSurfaceHigh
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
