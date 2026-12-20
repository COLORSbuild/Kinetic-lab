package com.example.ai

import android.util.Log
import com.example.model.CameraMotion
import com.example.model.CanvasPreset
import com.example.model.CaptionStyle
import com.example.model.CharacterKind
import com.example.model.CharacterPose
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.Scene
import com.example.model.ShapeKind
import com.example.model.StudioProject
import com.example.model.TransitionType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "VideoPromptGenerator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object VideoPromptGenerator {

    private val keyframeSchema = Schema.obj(
        properties = mapOf(
            "timeSec" to Schema.double(description = "Keyframe timestamp in seconds within scene"),
            "x" to Schema.double(description = "Normalized X center position 0.1 to 0.9"),
            "y" to Schema.double(description = "Normalized Y center position 0.15 to 0.85"),
            "scale" to Schema.double(description = "Scale multiplier 0.3 to 2.0"),
            "rotationDeg" to Schema.double(description = "Rotation in degrees -180 to 180"),
            "opacity" to Schema.double(description = "Opacity 0.0 to 1.0"),
            "easing" to Schema.enumeration(
                values = listOf("LINEAR", "EASE_IN", "EASE_OUT", "EASE_IN_OUT", "BOUNCE"),
                description = "Easing curve arriving at this keyframe"
            )
        )
    )

    private val layerSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short layer name (max 16 chars)"),
            "type" to Schema.enumeration(values = listOf("CHARACTER", "SHAPE", "CAPTION")),
            "colorHex" to Schema.string(description = "Vibrant 6-digit hex color like #00FF88"),
            "neonGlow" to Schema.boolean(description = "Enable neon glow halo"),
            "startTimeSec" to Schema.double(description = "Layer appear time in seconds"),
            "endTimeSec" to Schema.double(description = "Layer disappear time in seconds"),
            "characterKind" to Schema.enumeration(values = listOf("BOT", "HERO", "CAT", "GHOST")),
            "characterPose" to Schema.enumeration(values = listOf("IDLE", "WAVE", "WALK", "BOUNCE", "TALK")),
            "shapeKind" to Schema.enumeration(values = listOf("CIRCLE", "RECT", "STAR", "TRIANGLE", "BUBBLE", "ARROW", "RING")),
            "captionText" to Schema.string(description = "Punchy short kinetic caption (max 5 words)"),
            "captionStyle" to Schema.enumeration(values = listOf("WORD_POP", "TYPEWRITER", "BOUNCE_IN", "SLIDE_UP", "NEON_GLOW", "GLITCH")),
            "captionPillBg" to Schema.boolean(description = "Dark translucent pill behind caption"),
            "keyframes" to Schema.array(items = keyframeSchema, description = "2 to 4 keyframes animating the layer")
        ),
        optionalProperties = listOf("characterKind", "characterPose", "shapeKind", "captionText", "captionStyle", "captionPillBg")
    )

    private val cameraSchema = Schema.obj(
        properties = mapOf(
            "zoomStart" to Schema.double(description = "Camera zoom at scene start (0.85 to 1.4)"),
            "zoomEnd" to Schema.double(description = "Camera zoom at scene end (0.85 to 1.4)"),
            "panXStart" to Schema.double(description = "Camera pan X start (-0.12 to 0.12)"),
            "panXEnd" to Schema.double(description = "Camera pan X end (-0.12 to 0.12)"),
            "panYStart" to Schema.double(description = "Camera pan Y start (-0.12 to 0.12)"),
            "panYEnd" to Schema.double(description = "Camera pan Y end (-0.12 to 0.12)"),
            "shakeIntensity" to Schema.double(description = "Handheld camera shake 0.0 to 0.6")
        )
    )

    private val sceneSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short scene name (max 16 chars)"),
            "durationSec" to Schema.double(description = "Scene duration 2.5 to 5.5 seconds"),
            "bgColorHex" to Schema.string(description = "Dark moody top background hex like #0E1D16"),
            "bgGradientEndHex" to Schema.string(description = "Darker bottom background hex like #050907"),
            "showGrid" to Schema.boolean(description = "Show subtle neon grid"),
            "transitionIn" to Schema.enumeration(values = listOf("NONE", "FADE", "SLIDE_LEFT", "SLIDE_UP", "ZOOM_CUT", "FLASH_NEON")),
            "camera" to cameraSchema,
            "layers" to Schema.array(items = layerSchema, description = "3 to 5 stacked layers from back to front")
        )
    )

    private val projectSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short video title (max 24 chars)"),
            "scenes" to Schema.array(items = sceneSchema, description = "Sequential storyboard scenes")
        )
    )

    private val directorInstruction = content {
        text(
            """
            You are an expert 2D motion graphics director for KineticLab, a dark-mode neon animation studio.
            Given a user's video prompt, generate a cohesive, dynamic multi-scene animated project JSON matching the schema strictly.
            Visual craft rules:
            - Always use dark atmospheric scene backgrounds (e.g., #0E1D16, #101926, #211226, #261710, #0A291D) fading to near-black (#050807, #06090F).
            - Pair vibrant neon accent colors harmoniously (#00FF88 neon green, #9BFF3B lime, #00E5FF cyan, #FFC145 amber, #FF4D6D rose, #9D7BFF violet, #FFFFFF white).
            - Stack 3 to 5 layers per scene from BACK to FRONT: start with animated background SHAPE accent(s) (RING, STAR, CIRCLE, TRIANGLE, ARROW), then a main CHARACTER (BOT, HERO, CAT, GHOST) with expressive pose (WAVE, WALK, BOUNCE, TALK, IDLE) centered around y=0.45..0.55, and finish with a bold kinetic CAPTION near y=0.74..0.82 (or y=0.20 for title hooks).
            - Give every layer 2 to 4 keyframes with real motion arcs (smooth entrance bounce/scale, slide across screen, floating rotation, fade-in). Avoid static layers!
            - Keep captions punchy (2 to 5 uppercase words) matching the prompt story.
            - Use subtle camera push-ins (zoom 1.0 -> 1.18), pans, and occasional impact shake (0.15..0.45) plus dynamic scene transitions.
            - Ensure layer startTimeSec/endTimeSec stay within [0, durationSec] and keyframe timeSec stays within [0, durationSec].
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = projectSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = directorInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = directorInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateProject(
        userPrompt: String,
        preset: CanvasPreset,
        sceneCount: Int,
        onStreamProgress: (charsReceived: Int, statusText: String) -> Unit
    ): StudioProject {
        val fullPrompt = """
            Create a $sceneCount-scene animated 2D video in ${preset.label} format (${preset.width}x${preset.height}).
            User request: "$userPrompt"
            Generate exactly $sceneCount scenes with strong visual storytelling, expressive motion keyframes, camera motion, and kinetic captions.
        """.trimIndent()

        val jsonText = runWithFallback { model ->
            onStreamProgress(0, "Directing scenes & keyframes…")
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamProgress(buffer.length, "Building storyboard… (${buffer.length} chars)")
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty storyboard.")
        }
        return parseProjectJson(jsonText, preset)
    }

    private fun parseProjectJson(rawJson: String, preset: CanvasPreset): StudioProject {
        val root = JSONObject(rawJson)
        val title = root.optString("title", "AI Cut").take(28).ifBlank { "AI Cut" }
        val scenesArr = root.optJSONArray("scenes") ?: JSONArray()
        val scenes = buildList {
            for (i in 0 until scenesArr.length()) {
                val sObj = scenesArr.optJSONObject(i) ?: continue
                add(parseScene(sObj, i))
            }
        }
        if (scenes.isEmpty()) {
            throw IllegalStateException("No scenes were generated. Try a more descriptive prompt.")
        }
        return StudioProject(
            id = UUID.randomUUID().toString(),
            title = title,
            updatedAtMs = System.currentTimeMillis(),
            canvasPreset = preset,
            canvasWidth = preset.width,
            canvasHeight = preset.height,
            fps = 30,
            scenes = scenes
        )
    }

    private fun parseScene(obj: JSONObject, index: Int): Scene {
        val duration = obj.optDouble("durationSec", 3.5).toFloat().coerceIn(2.0f, 8.0f)
        val camObj = obj.optJSONObject("camera")
        val camera = if (camObj != null) {
            CameraMotion(
                zoomStart = camObj.optDouble("zoomStart", 1.0).toFloat().coerceIn(0.75f, 1.8f),
                zoomEnd = camObj.optDouble("zoomEnd", 1.15).toFloat().coerceIn(0.75f, 1.8f),
                panXStart = camObj.optDouble("panXStart", 0.0).toFloat().coerceIn(-0.25f, 0.25f),
                panXEnd = camObj.optDouble("panXEnd", 0.0).toFloat().coerceIn(-0.25f, 0.25f),
                panYStart = camObj.optDouble("panYStart", 0.0).toFloat().coerceIn(-0.25f, 0.25f),
                panYEnd = camObj.optDouble("panYEnd", 0.0).toFloat().coerceIn(-0.25f, 0.25f),
                shakeIntensity = camObj.optDouble("shakeIntensity", 0.0).toFloat().coerceIn(0f, 0.8f)
            )
        } else CameraMotion()

        val layersArr = obj.optJSONArray("layers") ?: JSONArray()
        val layers = buildList {
            for (i in 0 until layersArr.length()) {
                val lObj = layersArr.optJSONObject(i) ?: continue
                add(parseLayer(lObj, duration))
            }
        }

        return Scene(
            id = UUID.randomUUID().toString(),
            name = obj.optString("name", "Scene ${index + 1}").take(18).ifBlank { "Scene ${index + 1}" },
            durationSec = duration,
            bgColorHex = parseHexColor(obj.optString("bgColorHex"), 0xFF0E1D16L),
            bgGradientEndHex = parseHexColor(obj.optString("bgGradientEndHex"), 0xFF050907L),
            showGrid = obj.optBoolean("showGrid", true),
            transitionIn = enumOrDefault(obj.optString("transitionIn"), if (index == 0) TransitionType.FADE else TransitionType.SLIDE_LEFT),
            transitionDurationSec = 0.45f,
            camera = camera,
            layers = layers
        )
    }

    private fun parseLayer(obj: JSONObject, sceneDuration: Float): Layer {
        val type = enumOrDefault(obj.optString("type"), LayerType.SHAPE)
        val start = obj.optDouble("startTimeSec", 0.0).toFloat().coerceIn(0f, (sceneDuration - 0.4f).coerceAtLeast(0f))
        val end = obj.optDouble("endTimeSec", sceneDuration.toDouble()).toFloat().coerceIn((start + 0.4f).coerceAtMost(sceneDuration), sceneDuration)

        val kfsArr = obj.optJSONArray("keyframes") ?: JSONArray()
        val keyframes = buildList {
            for (i in 0 until kfsArr.length()) {
                val k = kfsArr.optJSONObject(i) ?: continue
                add(
                    Keyframe(
                        id = UUID.randomUUID().toString(),
                        timeSec = k.optDouble("timeSec", 0.0).toFloat().coerceIn(0f, sceneDuration),
                        x = k.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                        y = k.optDouble("y", 0.5).toFloat().coerceIn(0.08f, 0.92f),
                        scale = k.optDouble("scale", 1.0).toFloat().coerceIn(0.2f, 2.4f),
                        rotationDeg = k.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-180f, 180f),
                        opacity = k.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                        easing = enumOrDefault(k.optString("easing"), EasingType.EASE_IN_OUT)
                    )
                )
            }
        }.sortedBy { it.timeSec }.ifEmpty {
            listOf(Keyframe(timeSec = start, x = 0.5f, y = 0.5f, scale = 1f, opacity = 1f))
        }

        return Layer(
            id = UUID.randomUUID().toString(),
            name = obj.optString("name", type.label).take(18).ifBlank { type.label },
            type = type,
            visible = true,
            locked = false,
            colorHex = parseHexColor(obj.optString("colorHex"), 0xFF00FF88L),
            neonGlow = obj.optBoolean("neonGlow", true),
            startTimeSec = start,
            endTimeSec = end,
            characterKind = enumOrDefault(obj.optString("characterKind"), CharacterKind.BOT),
            characterPose = enumOrDefault(obj.optString("characterPose"), CharacterPose.WAVE),
            shapeKind = enumOrDefault(obj.optString("shapeKind"), ShapeKind.RING),
            captionText = obj.optString("captionText", "MOTION").take(36).ifBlank { "MOTION" },
            captionStyle = enumOrDefault(obj.optString("captionStyle"), CaptionStyle.WORD_POP),
            captionSizeRatio = 0.064f,
            captionPillBg = obj.optBoolean("captionPillBg", true),
            keyframes = keyframes
        )
    }

    private fun parseHexColor(raw: String?, fallback: Long): Long {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return try {
            when (cleaned.length) {
                6 -> 0xFF000000L or cleaned.toLong(16)
                8 -> cleaned.toLong(16)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, fallback: T): T {
        if (value.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(value.trim().uppercase())
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
