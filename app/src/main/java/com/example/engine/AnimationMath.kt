package com.example.engine

import com.example.model.CameraMotion
import com.example.model.CameraState
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.Layer
import com.example.model.LayerPose
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object AnimationMath {

    fun applyEasing(tRaw: Float, easing: EasingType): Float {
        val t = tRaw.coerceIn(0f, 1f)
        return when (easing) {
            EasingType.LINEAR -> t
            EasingType.EASE_IN -> t * t * t
            EasingType.EASE_OUT -> {
                val inv = 1f - t
                1f - inv * inv * inv
            }
            EasingType.EASE_IN_OUT -> {
                if (t < 0.5f) 4f * t * t * t
                else {
                    val inv = -2f * t + 2f
                    1f - (inv * inv * inv) / 2f
                }
            }
            EasingType.BOUNCE -> bounceOut(t)
        }
    }

    private fun bounceOut(x: Float): Float {
        val n1 = 7.5625f
        val d1 = 2.75f
        return when {
            x < 1f / d1 -> n1 * x * x
            x < 2f / d1 -> {
                val t = x - 1.5f / d1
                n1 * t * t + 0.75f
            }
            x < 2.5f / d1 -> {
                val t = x - 2.25f / d1
                n1 * t * t + 0.9375f
            }
            else -> {
                val t = x - 2.625f / d1
                n1 * t * t + 0.984375f
            }
        }
    }

    fun evaluateLayerPose(layer: Layer, localTimeSec: Float): LayerPose {
        val sorted = layer.keyframes.sortedBy { it.timeSec }
        if (sorted.isEmpty()) {
            return LayerPose(0.5f, 0.5f, 1f, 0f, 1f)
        }
        if (sorted.size == 1 || localTimeSec <= sorted.first().timeSec) {
            val k = sorted.first()
            return LayerPose(k.x, k.y, k.scale, k.rotationDeg, k.opacity)
        }
        if (localTimeSec >= sorted.last().timeSec) {
            val k = sorted.last()
            return LayerPose(k.x, k.y, k.scale, k.rotationDeg, k.opacity)
        }

        var prev = sorted.first()
        var next = sorted.last()
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (localTimeSec in a.timeSec..b.timeSec) {
                prev = a
                next = b
                break
            }
        }
        val span = (next.timeSec - prev.timeSec).coerceAtLeast(0.0001f)
        val rawT = ((localTimeSec - prev.timeSec) / span).coerceIn(0f, 1f)
        val eased = applyEasing(rawT, next.easing)

        return LayerPose(
            x = lerp(prev.x, next.x, eased),
            y = lerp(prev.y, next.y, eased),
            scale = lerp(prev.scale, next.scale, eased),
            rotationDeg = lerp(prev.rotationDeg, next.rotationDeg, eased),
            opacity = lerp(prev.opacity, next.opacity, eased).coerceIn(0f, 1f)
        )
    }

    fun evaluateCamera(camera: CameraMotion, localTimeSec: Float, durationSec: Float): CameraState {
        val progress = (localTimeSec / durationSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val smooth = applyEasing(progress, EasingType.EASE_IN_OUT)
        val zoom = lerp(camera.zoomStart, camera.zoomEnd, smooth).coerceIn(0.4f, 4f)
        val panX = lerp(camera.panXStart, camera.panXEnd, smooth)
        val panY = lerp(camera.panYStart, camera.panYEnd, smooth)

        val shake = camera.shakeIntensity.coerceIn(0f, 1f)
        // Deterministic multi-frequency pseudo-shake so preview & video export match exactly
        val shakeX = if (shake > 0.001f) {
            ((sin(localTimeSec * 41.3f) * 0.6f + cos(localTimeSec * 73.7f) * 0.4f) * shake * 0.025f)
        } else 0f
        val shakeY = if (shake > 0.001f) {
            ((cos(localTimeSec * 53.1f) * 0.6f + sin(localTimeSec * 89.2f) * 0.4f) * shake * 0.025f)
        } else 0f

        return CameraState(zoom = zoom, panX = panX, panY = panY, shakeX = shakeX, shakeY = shakeY)
    }

    fun upsertKeyframe(
        keyframes: List<Keyframe>,
        timeSec: Float,
        x: Float,
        y: Float,
        scale: Float,
        rotationDeg: Float,
        opacity: Float,
        easing: EasingType = EasingType.EASE_IN_OUT,
        snapTolerance: Float = 0.08f
    ): List<Keyframe> {
        val existingIdx = keyframes.indexOfFirst { kotlin.math.abs(it.timeSec - timeSec) <= snapTolerance }
        val updated = keyframes.toMutableList()
        if (existingIdx >= 0) {
            val prev = updated[existingIdx]
            updated[existingIdx] = prev.copy(
                x = x,
                y = y,
                scale = scale,
                rotationDeg = rotationDeg,
                opacity = opacity,
                easing = easing
            )
        } else {
            updated.add(
                Keyframe(
                    timeSec = (timeSec * 100f).toInt() / 100f,
                    x = x,
                    y = y,
                    scale = scale,
                    rotationDeg = rotationDeg,
                    opacity = opacity,
                    easing = easing
                )
            )
        }
        return updated.sortedBy { it.timeSec }
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun formatTimecode(seconds: Float): String {
        val clamped = seconds.coerceAtLeast(0f)
        val totalMs = (clamped * 1000f).toInt()
        val mins = totalMs / 60000
        val secs = (totalMs % 60000) / 1000
        val tenths = (totalMs % 1000) / 100
        return if (mins > 0) String.format("%d:%02d.%d", mins, secs, tenths)
        else String.format("0:%02d.%d", secs, tenths)
    }

    fun pulseWave(timeSec: Float, freqHz: Float = 1f): Float =
        sin(timeSec * 2f * PI.toFloat() * freqHz)
}
