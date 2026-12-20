package com.example.model

import java.util.UUID

enum class CanvasPreset(val label: String, val width: Int, val height: Int) {
    VERTICAL("9:16", 720, 1280),
    LANDSCAPE("16:9", 1280, 720),
    SQUARE("1:1", 1080, 1080),
    CUSTOM("Custom", 1080, 1350)
}

enum class EasingType(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Smooth"),
    BOUNCE("Bounce")
}

enum class TransitionType(val label: String) {
    NONE("Cut"),
    FADE("Fade"),
    SLIDE_LEFT("Slide L"),
    SLIDE_UP("Slide Up"),
    ZOOM_CUT("Zoom"),
    FLASH_NEON("Neon Flash")
}

enum class LayerType(val label: String) {
    CHARACTER("Character"),
    SHAPE("Shape"),
    DOODLE("Doodle"),
    IMAGE("Image"),
    CAPTION("Caption")
}

enum class CharacterKind(val label: String) {
    BOT("Cyber Bot"),
    HERO("Stick Hero"),
    CAT("Neon Cat"),
    GHOST("Pixel Ghost")
}

enum class CharacterPose(val label: String) {
    IDLE("Idle"),
    WAVE("Wave"),
    WALK("Walk"),
    BOUNCE("Bounce"),
    TALK("Talk")
}

enum class ShapeKind(val label: String) {
    CIRCLE("Circle"),
    RECT("Card"),
    STAR("Star"),
    TRIANGLE("Triangle"),
    BUBBLE("Bubble"),
    ARROW("Arrow"),
    RING("Ring")
}

enum class CaptionStyle(val label: String) {
    WORD_POP("Word Pop"),
    TYPEWRITER("Typewriter"),
    BOUNCE_IN("Bounce In"),
    SLIDE_UP("Slide Up"),
    NEON_GLOW("Neon Glow"),
    GLITCH("Glitch")
}

data class Keyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeSec: Float,
    val x: Float,          // Normalized 0..1 relative to canvas width
    val y: Float,          // Normalized 0..1 relative to canvas height
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val easing: EasingType = EasingType.EASE_IN_OUT
)

data class DoodlePoint(val x: Float, val y: Float)

data class DoodleStroke(
    val points: List<DoodlePoint>,
    val colorHex: Long,
    val widthRatio: Float = 0.012f
)

data class Layer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: LayerType,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val colorHex: Long = 0xFF00FF88,
    val strokeColorHex: Long = 0xFF04140B,
    val neonGlow: Boolean = true,
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 4f,
    val characterKind: CharacterKind = CharacterKind.BOT,
    val characterPose: CharacterPose = CharacterPose.WAVE,
    val shapeKind: ShapeKind = ShapeKind.CIRCLE,
    val captionText: String = "MAKE IT MOVE",
    val captionStyle: CaptionStyle = CaptionStyle.WORD_POP,
    val captionSizeRatio: Float = 0.068f,
    val captionPillBg: Boolean = true,
    val imagePath: String? = null,
    val doodles: List<DoodleStroke> = emptyList(),
    val keyframes: List<Keyframe> = listOf(Keyframe(timeSec = 0f, x = 0.5f, y = 0.5f))
)

data class CameraMotion(
    val zoomStart: Float = 1f,
    val zoomEnd: Float = 1f,
    val panXStart: Float = 0f,  // Normalized -0.5..0.5
    val panXEnd: Float = 0f,
    val panYStart: Float = 0f,
    val panYEnd: Float = 0f,
    val shakeIntensity: Float = 0f // 0..1
)

data class Scene(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val durationSec: Float = 4f,
    val bgColorHex: Long = 0xFF0B1410,
    val bgGradientEndHex: Long = 0xFF050807,
    val showGrid: Boolean = true,
    val transitionIn: TransitionType = TransitionType.FADE,
    val transitionDurationSec: Float = 0.45f,
    val camera: CameraMotion = CameraMotion(),
    val layers: List<Layer> = emptyList()
)

data class AudioTrack(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val localPath: String,
    val volume: Float = 0.85f,
    val offsetSec: Float = 0f,
    val muted: Boolean = false
)

data class StudioProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Studio",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val canvasPreset: CanvasPreset = CanvasPreset.VERTICAL,
    val canvasWidth: Int = CanvasPreset.VERTICAL.width,
    val canvasHeight: Int = CanvasPreset.VERTICAL.height,
    val fps: Int = 30,
    val scenes: List<Scene> = emptyList(),
    val audioTrack: AudioTrack? = null
) {
    val totalDurationSec: Float
        get() = scenes.sumOf { it.durationSec.toDouble() }.toFloat().coerceAtLeast(0.5f)

    fun sceneStartSec(sceneId: String): Float {
        var acc = 0f
        for (scene in scenes) {
            if (scene.id == sceneId) return acc
            acc += scene.durationSec
        }
        return 0f
    }

    fun sceneAt(globalTimeSec: Float): SceneWindow? {
        if (scenes.isEmpty()) return null
        val clamped = globalTimeSec.coerceIn(0f, totalDurationSec)
        var acc = 0f
        scenes.forEachIndexed { idx, scene ->
            val end = acc + scene.durationSec
            if (clamped < end || idx == scenes.lastIndex) {
                val prev = if (idx > 0) scenes[idx - 1] else null
                return SceneWindow(
                    index = idx,
                    scene = scene,
                    previousScene = prev,
                    startSec = acc,
                    localTimeSec = (clamped - acc).coerceIn(0f, scene.durationSec)
                )
            }
            acc = end
        }
        return null
    }
}

data class SceneWindow(
    val index: Int,
    val scene: Scene,
    val previousScene: Scene?,
    val startSec: Float,
    val localTimeSec: Float
)

data class LayerPose(
    val x: Float,
    val y: Float,
    val scale: Float,
    val rotationDeg: Float,
    val opacity: Float
)

data class CameraState(
    val zoom: Float,
    val panX: Float,
    val panY: Float,
    val shakeX: Float,
    val shakeY: Float
)
