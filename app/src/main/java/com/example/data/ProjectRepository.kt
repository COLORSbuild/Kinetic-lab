package com.example.data

import android.content.Context
import com.example.model.CameraMotion
import com.example.model.CanvasPreset
import com.example.model.CaptionStyle
import com.example.model.CharacterKind
import com.example.model.CharacterPose
import com.example.model.DoodlePoint
import com.example.model.DoodleStroke
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.Scene
import com.example.model.ShapeKind
import com.example.model.StudioProject
import com.example.model.TransitionType
import java.io.File

class ProjectRepository(private val context: Context) {

    private val projectsDir: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    fun loadAll(): List<StudioProject> {
        val files = projectsDir.listFiles { f -> f.extension == "json" } ?: emptyArray()
        val parsed = files.mapNotNull { file ->
            try {
                ProjectSerializer.fromJson(file.readText(), context)
            } catch (_: Exception) {
                null
            }
        }.sortedByDescending { it.updatedAtMs }

        if (parsed.isEmpty()) {
            val starter = createStarterProject()
            save(starter)
            return listOf(starter)
        }
        return parsed
    }

    fun save(project: StudioProject) {
        val stamped = project.copy(updatedAtMs = System.currentTimeMillis())
        val file = File(projectsDir, "${stamped.id}.json")
        file.writeText(ProjectSerializer.toJson(stamped, embedMedia = false))
    }

    fun delete(projectId: String) {
        val file = File(projectsDir, "$projectId.json")
        if (file.exists()) file.delete()
    }

    fun createBlankProject(title: String = "New Cut", preset: CanvasPreset = CanvasPreset.VERTICAL): StudioProject {
        return StudioProject(
            title = title,
            canvasPreset = preset,
            canvasWidth = preset.width,
            canvasHeight = preset.height,
            scenes = listOf(
                Scene(
                    name = "Scene 1",
                    durationSec = 4f,
                    bgColorHex = 0xFF0B1410,
                    bgGradientEndHex = 0xFF050807,
                    layers = listOf(
                        Layer(
                            name = "Title Caption",
                            type = LayerType.CAPTION,
                            captionText = "SCENE ONE",
                            captionStyle = CaptionStyle.WORD_POP,
                            colorHex = 0xFF00FF88,
                            endTimeSec = 4f,
                            keyframes = listOf(
                                Keyframe(timeSec = 0f, x = 0.5f, y = 0.5f, scale = 0.8f, opacity = 0f),
                                Keyframe(timeSec = 0.5f, x = 0.5f, y = 0.5f, scale = 1f, opacity = 1f, easing = EasingType.BOUNCE)
                            )
                        )
                    )
                )
            )
        )
    }

    fun createStarterProject(): StudioProject {
        val scene1 = Scene(
            name = "Neon Intro",
            durationSec = 4.0f,
            bgColorHex = 0xFF0E1D16,
            bgGradientEndHex = 0xFF050907,
            showGrid = true,
            transitionIn = TransitionType.FADE,
            camera = CameraMotion(zoomStart = 1.0f, zoomEnd = 1.16f, panYStart = 0.02f, panYEnd = -0.02f, shakeIntensity = 0.08f),
            layers = listOf(
                Layer(
                    name = "Pulse Ring",
                    type = LayerType.SHAPE,
                    shapeKind = ShapeKind.RING,
                    colorHex = 0xFF00FF88,
                    neonGlow = true,
                    startTimeSec = 0f,
                    endTimeSec = 4f,
                    keyframes = listOf(
                        Keyframe(timeSec = 0f, x = 0.5f, y = 0.44f, scale = 0.55f, rotationDeg = 0f, opacity = 0.25f),
                        Keyframe(timeSec = 2f, x = 0.5f, y = 0.44f, scale = 1.65f, rotationDeg = 90f, opacity = 0.85f, easing = EasingType.EASE_OUT),
                        Keyframe(timeSec = 4f, x = 0.5f, y = 0.44f, scale = 2.0f, rotationDeg = 180f, opacity = 0.15f, easing = EasingType.EASE_IN_OUT)
                    )
                ),
                Layer(
                    name = "Spark Star",
                    type = LayerType.SHAPE,
                    shapeKind = ShapeKind.STAR,
                    colorHex = 0xFF9BFF3B,
                    neonGlow = true,
                    startTimeSec = 0.2f,
                    endTimeSec = 4f,
                    keyframes = listOf(
                        Keyframe(timeSec = 0.2f, x = 0.22f, y = 0.28f, scale = 0.2f, rotationDeg = -45f, opacity = 0f),
                        Keyframe(timeSec = 1.0f, x = 0.24f, y = 0.26f, scale = 0.65f, rotationDeg = 20f, opacity = 1f, easing = EasingType.BOUNCE),
                        Keyframe(timeSec = 3.8f, x = 0.20f, y = 0.23f, scale = 0.55f, rotationDeg = 160f, opacity = 0.8f, easing = EasingType.EASE_IN_OUT)
                    )
                ),
                Layer(
                    name = "Cyber Bot",
                    type = LayerType.CHARACTER,
                    characterKind = CharacterKind.BOT,
                    characterPose = CharacterPose.WAVE,
                    colorHex = 0xFF00FF88,
                    neonGlow = true,
                    startTimeSec = 0f,
                    endTimeSec = 4f,
                    keyframes = listOf(
                        Keyframe(timeSec = 0f, x = 0.5f, y = 0.68f, scale = 0.65f, opacity = 0f),
                        Keyframe(timeSec = 0.7f, x = 0.5f, y = 0.47f, scale = 1.08f, opacity = 1f, easing = EasingType.BOUNCE),
                        Keyframe(timeSec = 3.0f, x = 0.52f, y = 0.45f, scale = 1.12f, rotationDeg = 4f, opacity = 1f, easing = EasingType.EASE_IN_OUT)
                    )
                ),
                Layer(
                    name = "Hero Caption",
                    type = LayerType.CAPTION,
                    captionText = "FRAME BY FRAME",
                    captionStyle = CaptionStyle.WORD_POP,
                    colorHex = 0xFF00FF88,
                    captionSizeRatio = 0.068f,
                    captionPillBg = true,
                    startTimeSec = 0.35f,
                    endTimeSec = 4f,
                    keyframes = listOf(
                        Keyframe(timeSec = 0.35f, x = 0.5f, y = 0.76f, scale = 0.85f, opacity = 0f),
                        Keyframe(timeSec = 0.8f, x = 0.5f, y = 0.76f, scale = 1f, opacity = 1f, easing = EasingType.BOUNCE)
                    )
                )
            )
        )

        val scene2 = Scene(
            name = "Action Drop",
            durationSec = 3.5f,
            bgColorHex = 0xFF0C1814,
            bgGradientEndHex = 0xFF040706,
            showGrid = true,
            transitionIn = TransitionType.SLIDE_LEFT,
            transitionDurationSec = 0.45f,
            camera = CameraMotion(zoomStart = 1.22f, zoomEnd = 1.0f, panXStart = -0.05f, panXEnd = 0.04f, shakeIntensity = 0.35f),
            layers = listOf(
                Layer(
                    name = "Motion Doodle",
                    type = LayerType.DOODLE,
                    colorHex = 0xFF00E5FF,
                    neonGlow = true,
                    startTimeSec = 0f,
                    endTimeSec = 3.5f,
                    doodles = listOf(
                        DoodleStroke(
                            points = listOf(
                                DoodlePoint(-0.28f, 0.05f),
                                DoodlePoint(-0.14f, -0.08f),
                                DoodlePoint(0.0f, 0.04f),
                                DoodlePoint(0.15f, -0.07f),
                                DoodlePoint(0.30f, 0.02f)
                            ),
                            colorHex = 0xFF00E5FF,
                            widthRatio = 0.014f
                        )
                    ),
                    keyframes = listOf(
                        Keyframe(timeSec = 0f, x = 0.5f, y = 0.33f, scale = 1.1f, opacity = 0.85f),
                        Keyframe(timeSec = 3.5f, x = 0.5f, y = 0.31f, scale = 1.25f, rotationDeg = -6f, opacity = 0.95f)
                    )
                ),
                Layer(
                    name = "Runner Cat",
                    type = LayerType.CHARACTER,
                    characterKind = CharacterKind.CAT,
                    characterPose = CharacterPose.BOUNCE,
                    colorHex = 0xFF9BFF3B,
                    neonGlow = true,
                    startTimeSec = 0f,
                    endTimeSec = 3.5f,
                    keyframes = listOf(
                        Keyframe(timeSec = 0f, x = 0.16f, y = 0.52f, scale = 0.92f, opacity = 1f),
                        Keyframe(timeSec = 2.6f, x = 0.82f, y = 0.50f, scale = 1.05f, rotationDeg = 8f, opacity = 1f, easing = EasingType.EASE_IN_OUT)
                    )
                ),
                Layer(
                    name = "Drop Caption",
                    type = LayerType.CAPTION,
                    captionText = "PRIVATE • OFFLINE • .WEBM",
                    captionStyle = CaptionStyle.NEON_GLOW,
                    colorHex = 0xFF00FF88,
                    captionSizeRatio = 0.055f,
                    captionPillBg = true,
                    startTimeSec = 0.25f,
                    endTimeSec = 3.5f,
                    keyframes = listOf(
                        Keyframe(timeSec = 0.25f, x = 0.5f, y = 0.78f, scale = 0.9f, opacity = 0f),
                        Keyframe(timeSec = 0.7f, x = 0.5f, y = 0.78f, scale = 1f, opacity = 1f, easing = EasingType.EASE_OUT)
                    )
                )
            )
        )

        return StudioProject(
            title = "Neon Intro",
            canvasPreset = CanvasPreset.VERTICAL,
            canvasWidth = CanvasPreset.VERTICAL.width,
            canvasHeight = CanvasPreset.VERTICAL.height,
            fps = 30,
            scenes = listOf(scene1, scene2)
        )
    }
}
