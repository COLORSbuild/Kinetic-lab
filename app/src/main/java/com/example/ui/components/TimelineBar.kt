package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AnimationMath
import com.example.model.Layer
import com.example.model.StudioProject
import com.example.ui.theme.KeyframeAmber
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SelectionCyan
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun TimelineBar(
    project: StudioProject,
    selectedSceneId: String,
    selectedLayer: Layer?,
    globalTimeSec: Float,
    onSeek: (Float) -> Unit,
    onSelectScene: (String) -> Unit,
    onAddScene: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalDur = project.totalDurationSec.coerceAtLeast(0.5f)
    val latestTotal by rememberUpdatedState(totalDur)
    val playheadFrac = (globalTimeSec / totalDur).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .border(width = 1.dp, color = StudioHairline.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Scrubber Ruler + Timecode + Quick Add Scene
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "TIMELINE  •  ${project.scenes.size} SCENES  •  ${AnimationMath.formatTimecode(totalDur)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, NeonGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddScene)
                    .testTag("timeline_add_scene"),
                color = NeonGreen.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add scene", tint = NeonGreen, modifier = Modifier.size(13.dp))
                    Text("SCENE", style = MaterialTheme.typography.labelSmall, color = NeonGreen)
                }
            }
        }

        // Stacked Scene Blocks + Playhead + Keyframe Track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSurface)
                .border(1.dp, StudioHairline, RoundedCornerShape(10.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        onSeek(frac * latestTotal)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        onSeek(frac * latestTotal)
                    }
                }
                .testTag("timeline_scrubber")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Scene clips row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    project.scenes.forEachIndexed { idx, scene ->
                        val weight = (scene.durationSec / totalDur).coerceAtLeast(0.08f)
                        val isSelected = scene.id == selectedSceneId
                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(scene.bgColorHex), Color(scene.bgGradientEndHex))
                                    )
                                )
                                .border(
                                    width = if (isSelected) 1.6.dp else 0.8.dp,
                                    color = if (isSelected) NeonGreen else StudioHairline,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable { onSelectScene(scene.id) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${idx + 1}. ${scene.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) NeonGreen else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${String.format("%.1f", scene.durationSec)}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "${scene.layers.size}L",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Keyframe diamonds strip (for selected layer) + Audio waveform strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .background(StudioSurfaceElevated.copy(alpha = 0.7f))
                ) {
                    val audio = project.audioTrack
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Audio waveform visual bar if audio attached
                        if (audio != null) {
                            val waveColor = if (audio.muted) TextMuted.copy(alpha = 0.35f) else SelectionCyan.copy(alpha = 0.42f)
                            val bars = 64
                            val stepX = size.width / bars
                            for (i in 0 until bars) {
                                val amp = (0.2f + 0.7f * abs(sin(i * 0.65f + 1.2f) * sin(i * 0.23f)))
                                val h = size.height * amp * 0.75f
                                val x = i * stepX + stepX / 2f
                                drawLine(
                                    color = waveColor,
                                    start = Offset(x, (size.height - h) / 2f),
                                    end = Offset(x, (size.height + h) / 2f),
                                    strokeWidth = 2.5f
                                )
                            }
                        }

                        // Keyframe diamonds for selected layer
                        val sceneStart = project.sceneStartSec(selectedSceneId)
                        selectedLayer?.keyframes?.forEach { kf ->
                            val frac = ((sceneStart + kf.timeSec) / totalDur).coerceIn(0f, 1f)
                            val cx = frac * size.width
                            val cy = size.height / 2f
                            val r = 5.5f
                            val diamond = Path().apply {
                                moveTo(cx, cy - r)
                                lineTo(cx + r, cy)
                                lineTo(cx, cy + r)
                                lineTo(cx - r, cy)
                                close()
                            }
                            drawPath(diamond, color = KeyframeAmber)
                        }
                    }

                    if (audio != null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = SelectionCyan, modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = audio.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = SelectionCyan.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (selectedLayer != null) {
                        Text(
                            text = "${selectedLayer.name} • ${selectedLayer.keyframes.size} KF",
                            style = MaterialTheme.typography.labelSmall,
                            color = KeyframeAmber.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(horizontal = 6.dp)
                        )
                    }
                }
            }

            // Neon green playhead needle overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val px = playheadFrac * size.width
                drawLine(
                    color = NeonGreen,
                    start = Offset(px, 0f),
                    end = Offset(px, size.height),
                    strokeWidth = 3f
                )
                val cap = Path().apply {
                    moveTo(px - 7f, 0f)
                    lineTo(px + 7f, 0f)
                    lineTo(px, 10f)
                    close()
                }
                drawPath(cap, color = NeonGreen)
            }
        }
    }
}
