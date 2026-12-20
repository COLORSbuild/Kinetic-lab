package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.engine.AnimationMath
import com.example.engine.StudioRenderer
import com.example.model.DoodlePoint
import com.example.model.DoodleStroke
import com.example.model.StudioProject
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SelectionCyan
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun StageViewport(
    project: StudioProject,
    globalTimeSec: Float,
    selectedLayerId: String?,
    isPlaying: Boolean,
    isDoodleMode: Boolean,
    brushColorHex: Long,
    brushWidthRatio: Float,
    showGuides: Boolean,
    onSelectLayer: (String?) -> Unit,
    onTransformLayer: (dxNorm: Float, dyNorm: Float, zoomMul: Float, rotDelta: Float) -> Unit,
    onAddDoodleStroke: (DoodleStroke) -> Unit,
    onAspectRatioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStrokePoints = remember { mutableStateListOf<DoodlePoint>() }
    var stageWidthPx by remember { mutableStateOf(1f) }
    var stageHeightPx by remember { mutableStateOf(1f) }

    val latestProject by rememberUpdatedState(project)
    val latestTime by rememberUpdatedState(globalTimeSec)
    val latestSelectedId by rememberUpdatedState(selectedLayerId)
    val latestBrushColor by rememberUpdatedState(brushColorHex)
    val latestBrushWidth by rememberUpdatedState(brushWidthRatio)
    val latestDoodleMode by rememberUpdatedState(isDoodleMode)

    val aspect = (project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1).toFloat())
        .coerceIn(0.35f, 2.6f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val availW = maxWidth
        val availH = maxHeight
        val frameModifier = if (availW / availH > aspect) {
            Modifier
                .height(availH)
                .aspectRatio(aspect)
        } else {
            Modifier
                .width(availW)
                .aspectRatio(aspect)
        }

        Box(
            modifier = frameModifier
                .shadow(16.dp, RoundedCornerShape(14.dp), ambientColor = NeonGreen.copy(alpha = 0.25f), spotColor = NeonGreen.copy(alpha = 0.25f))
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isDoodleMode) 2.dp else 1.2.dp,
                    color = if (isDoodleMode) SelectionCyan else StudioHairline.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isDoodleMode, isPlaying) {
                        if (isDoodleMode) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    activeStrokePoints.clear()
                                    activeStrokePoints.add(
                                        DoodlePoint(
                                            (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        )
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activeStrokePoints.add(
                                        DoodlePoint(
                                            (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        )
                                    )
                                },
                                onDragEnd = {
                                    if (activeStrokePoints.size >= 2) {
                                        onAddDoodleStroke(
                                            DoodleStroke(
                                                points = activeStrokePoints.toList(),
                                                colorHex = latestBrushColor,
                                                widthRatio = latestBrushWidth
                                            )
                                        )
                                    }
                                    activeStrokePoints.clear()
                                },
                                onDragCancel = {
                                    activeStrokePoints.clear()
                                }
                            )
                        } else if (!isPlaying) {
                            detectTransformGestures { _, pan, zoom, rotation ->
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                if (latestSelectedId != null) {
                                    onTransformLayer(pan.x / w, pan.y / h, zoom, rotation)
                                }
                            }
                        }
                    }
                    .pointerInput(isDoodleMode) {
                        if (!isDoodleMode) {
                            detectTapGestures { offset ->
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val tx = offset.x / w
                                val ty = offset.y / h
                                val win = latestProject.sceneAt(latestTime) ?: return@detectTapGestures
                                val hit = win.scene.layers.asReversed().firstOrNull { layer ->
                                    if (!layer.visible) return@firstOrNull false
                                    if (win.localTimeSec < layer.startTimeSec || win.localTimeSec > layer.endTimeSec) return@firstOrNull false
                                    val pose = AnimationMath.evaluateLayerPose(layer, win.localTimeSec)
                                    hypot(tx - pose.x, ty - pose.y) < 0.20f * pose.scale.coerceIn(0.6f, 2f)
                                }
                                onSelectLayer(hit?.id)
                            }
                        }
                    }
            ) {
                stageWidthPx = size.width
                stageHeightPx = size.height

                drawIntoCanvas { canvas ->
                    StudioRenderer.renderProjectFrame(
                        canvas = canvas.nativeCanvas,
                        width = size.width,
                        height = size.height,
                        project = latestProject,
                        globalTimeSec = latestTime,
                        selectedLayerId = latestSelectedId,
                        showSelectionBox = !isPlaying && !latestDoodleMode
                    )
                }

                // Subtle rule-of-thirds safe guide overlay
                if (showGuides && !isPlaying) {
                    val guideColor = Color(0x28FFFFFF)
                    drawLine(guideColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeWidth = 1f)
                    drawLine(guideColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), strokeWidth = 1f)
                    drawLine(guideColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), strokeWidth = 1f)
                    drawLine(guideColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), strokeWidth = 1f)
                }

                // Live doodle ink preview while dragging finger
                if (activeStrokePoints.size >= 2) {
                    val strokePath = Path().apply {
                        activeStrokePoints.forEachIndexed { i, pt ->
                            val sx = pt.x * size.width
                            val sy = pt.y * size.height
                            if (i == 0) moveTo(sx, sy) else lineTo(sx, sy)
                        }
                    }
                    val base = min(size.width, size.height)
                    drawPath(
                        path = strokePath,
                        color = Color(latestBrushColor),
                        style = Stroke(
                            width = (latestBrushWidth * base).coerceAtLeast(4f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // Corner HUD pills (Aspect Ratio & Live Mode)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ObsidianVoid.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.9.dp, NeonGreen.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onAspectRatioClick)
                ) {
                    Text(
                        text = "${project.canvasPreset.label} • ${project.canvasWidth}×${project.canvasHeight}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (isDoodleMode) {
                    Surface(
                        color = SelectionCyan.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, SelectionCyan, RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(SelectionCyan)
                            )
                            Text("DRAW ON STAGE", style = MaterialTheme.typography.labelSmall, color = SelectionCyan)
                        }
                    }
                } else if (isPlaying) {
                    Surface(
                        color = StudioSurface.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(0.8.dp, NeonGreen.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(NeonGreen)
                            )
                            Text("PLAY", style = MaterialTheme.typography.labelSmall, color = NeonGreen)
                        }
                    }
                }
            }
        }
    }
}
