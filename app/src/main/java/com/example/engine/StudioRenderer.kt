package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import com.example.model.CaptionStyle
import com.example.model.CharacterKind
import com.example.model.CharacterPose
import com.example.model.EasingType
import com.example.model.Layer
import com.example.model.LayerPose
import com.example.model.LayerType
import com.example.model.Scene
import com.example.model.ShapeKind
import com.example.model.StudioProject
import com.example.model.TransitionType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object StudioRenderer {

    private val imageCache = object : LruCache<String, Bitmap>(16) {}
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val path = Path()
    private val rect = RectF()

    fun clearBitmapCache() {
        imageCache.evictAll()
    }

    fun getOrLoadBitmap(filePath: String): Bitmap? {
        imageCache.get(filePath)?.let { if (!it.isRecycled) return it }
        return try {
            val bmp = BitmapFactory.decodeFile(filePath)
            if (bmp != null) imageCache.put(filePath, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Single source of truth renderer used by both the live Compose Stage and offline VideoExporter.
     */
    fun renderProjectFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: StudioProject,
        globalTimeSec: Float,
        selectedLayerId: String? = null,
        showSelectionBox: Boolean = false
    ) {
        val window = project.sceneAt(globalTimeSec) ?: return
        val scene = window.scene
        val localT = window.localTimeSec
        val prevScene = window.previousScene
        val transDur = scene.transitionDurationSec.coerceIn(0.15f, scene.durationSec * 0.6f)
        val inTransition = prevScene != null && scene.transitionIn != TransitionType.NONE && localT < transDur

        if (!inTransition || prevScene == null) {
            renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
            return
        }

        val p = AnimationMath.applyEasing(localT / transDur, EasingType.EASE_IN_OUT)
        when (scene.transitionIn) {
            TransitionType.FADE -> {
                renderScene(canvas, width, height, prevScene, prevScene.durationSec, null, false)
                val save = canvas.saveLayerAlpha(0f, 0f, width, height, (p * 255).toInt())
                renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
                canvas.restoreToCount(save)
            }
            TransitionType.SLIDE_LEFT -> {
                canvas.save()
                canvas.translate(-width * p, 0f)
                renderScene(canvas, width, height, prevScene, prevScene.durationSec, null, false)
                canvas.restore()

                canvas.save()
                canvas.translate(width * (1f - p), 0f)
                renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
                canvas.restore()
            }
            TransitionType.SLIDE_UP -> {
                canvas.save()
                canvas.translate(0f, -height * p)
                renderScene(canvas, width, height, prevScene, prevScene.durationSec, null, false)
                canvas.restore()

                canvas.save()
                canvas.translate(0f, height * (1f - p))
                renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
                canvas.restore()
            }
            TransitionType.ZOOM_CUT -> {
                canvas.save()
                val outScale = 1f + p * 0.35f
                canvas.scale(outScale, outScale, width / 2f, height / 2f)
                renderScene(canvas, width, height, prevScene, prevScene.durationSec, null, false)
                canvas.restore()

                val save = canvas.saveLayerAlpha(0f, 0f, width, height, (p * 255).toInt())
                val inScale = 0.72f + 0.28f * p
                canvas.scale(inScale, inScale, width / 2f, height / 2f)
                renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
                canvas.restoreToCount(save)
            }
            TransitionType.FLASH_NEON -> {
                if (p < 0.5f) {
                    renderScene(canvas, width, height, prevScene, prevScene.durationSec, null, false)
                } else {
                    renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
                }
                val flashAlpha = (1f - kotlin.math.abs(p - 0.5f) * 2f).coerceIn(0f, 1f)
                paint.reset()
                paint.isAntiAlias = true
                paint.color = Color.argb((flashAlpha * 210).toInt(), 0, 255, 136)
                canvas.drawRect(0f, 0f, width, height, paint)
            }
            TransitionType.NONE -> {
                renderScene(canvas, width, height, scene, localT, selectedLayerId, showSelectionBox)
            }
        }
    }

    fun renderScene(
        canvas: Canvas,
        width: Float,
        height: Float,
        scene: Scene,
        localTimeSec: Float,
        selectedLayerId: String? = null,
        showSelectionBox: Boolean = false
    ) {
        // Clip to scene frame
        canvas.save()
        canvas.clipRect(0f, 0f, width, height)

        // Background gradient
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            0f, 0f, width * 0.4f, height,
            scene.bgColorHex.toInt(),
            scene.bgGradientEndHex.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null

        // Subtle studio grid
        if (scene.showGrid) {
            drawStudioGrid(canvas, width, height)
        }

        // Camera transform (zoom, pan, deterministic shake)
        val cam = AnimationMath.evaluateCamera(scene.camera, localTimeSec, scene.durationSec)
        canvas.save()
        val cx = width / 2f
        val cy = height / 2f
        canvas.translate((cam.panX + cam.shakeX) * width, (cam.panY + cam.shakeY) * height)
        canvas.scale(cam.zoom, cam.zoom, cx, cy)

        // Layers
        for (layer in scene.layers) {
            if (!layer.visible) continue
            if (localTimeSec < layer.startTimeSec || localTimeSec > layer.endTimeSec) continue
            val pose = AnimationMath.evaluateLayerPose(layer, localTimeSec)
            if (pose.opacity <= 0.005f) continue
            drawLayer(canvas, width, height, layer, pose, localTimeSec)

            if (showSelectionBox && layer.id == selectedLayerId) {
                drawSelectionFrame(canvas, width, height, layer, pose)
            }
        }

        canvas.restore()
        canvas.restore()
    }

    private fun drawStudioGrid(canvas: Canvas, width: Float, height: Float) {
        val step = min(width, height) / 8f
        strokePaint.reset()
        strokePaint.isAntiAlias = true
        strokePaint.color = Color.argb(26, 0, 255, 136)
        strokePaint.strokeWidth = (min(width, height) * 0.002f).coerceAtLeast(1f)
        var x = step
        while (x < width) {
            canvas.drawLine(x, 0f, x, height, strokePaint)
            x += step
        }
        var y = step
        while (y < height) {
            canvas.drawLine(0f, y, width, y, strokePaint)
            y += step
        }
    }

    private fun drawLayer(
        canvas: Canvas,
        width: Float,
        height: Float,
        layer: Layer,
        pose: LayerPose,
        localTimeSec: Float
    ) {
        val base = min(width, height)
        val px = pose.x * width
        val py = pose.y * height

        canvas.save()
        canvas.translate(px, py)
        canvas.rotate(pose.rotationDeg)
        canvas.scale(pose.scale, pose.scale)

        val alpha = (pose.opacity * 255f).toInt().coerceIn(0, 255)
        when (layer.type) {
            LayerType.CHARACTER -> drawCharacter(canvas, base * 0.28f, layer, localTimeSec, alpha)
            LayerType.SHAPE -> drawShape(canvas, base * 0.16f, layer, alpha)
            LayerType.DOODLE -> drawDoodle(canvas, width, height, layer, alpha)
            LayerType.IMAGE -> drawImage(canvas, base * 0.42f, layer, alpha)
            LayerType.CAPTION -> drawCaption(canvas, width, base, layer, localTimeSec, alpha)
        }
        canvas.restore()
    }

    private fun applyGlow(p: Paint, colorInt: Int, enabled: Boolean, radius: Float) {
        if (enabled && radius > 0.5f) {
            p.setShadowLayer(radius.coerceAtMost(16f), 0f, 0f, colorInt)
        } else {
            p.clearShadowLayer()
        }
    }

    private fun drawShape(canvas: Canvas, radius: Float, layer: Layer, alpha: Int) {
        val colorInt = layer.colorHex.toInt()
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(alpha, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))
        applyGlow(paint, paint.color, layer.neonGlow, radius * 0.22f)

        strokePaint.reset()
        strokePaint.isAntiAlias = true
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND
        strokePaint.color = paint.color
        strokePaint.strokeWidth = radius * 0.16f
        applyGlow(strokePaint, paint.color, layer.neonGlow, radius * 0.2f)

        when (layer.shapeKind) {
            ShapeKind.CIRCLE -> canvas.drawCircle(0f, 0f, radius, paint)
            ShapeKind.RING -> canvas.drawCircle(0f, 0f, radius, strokePaint)
            ShapeKind.RECT -> {
                rect.set(-radius * 1.15f, -radius * 0.72f, radius * 1.15f, radius * 0.72f)
                canvas.drawRoundRect(rect, radius * 0.24f, radius * 0.24f, paint)
            }
            ShapeKind.TRIANGLE -> {
                path.reset()
                path.moveTo(0f, -radius)
                path.lineTo(radius * 0.95f, radius * 0.8f)
                path.lineTo(-radius * 0.95f, radius * 0.8f)
                path.close()
                canvas.drawPath(path, paint)
            }
            ShapeKind.STAR -> {
                path.reset()
                val points = 5
                for (i in 0 until points * 2) {
                    val r = if (i % 2 == 0) radius else radius * 0.44f
                    val angle = i * PI / points - PI / 2
                    val sx = (cos(angle) * r).toFloat()
                    val sy = (sin(angle) * r).toFloat()
                    if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            ShapeKind.BUBBLE -> {
                rect.set(-radius * 1.25f, -radius * 0.78f, radius * 1.25f, radius * 0.56f)
                canvas.drawRoundRect(rect, radius * 0.3f, radius * 0.3f, paint)
                path.reset()
                path.moveTo(-radius * 0.25f, radius * 0.5f)
                path.lineTo(-radius * 0.52f, radius * 0.95f)
                path.lineTo(radius * 0.14f, radius * 0.5f)
                path.close()
                canvas.drawPath(path, paint)
            }
            ShapeKind.ARROW -> {
                path.reset()
                path.moveTo(-radius * 1.1f, -radius * 0.32f)
                path.lineTo(radius * 0.25f, -radius * 0.32f)
                path.lineTo(radius * 0.25f, -radius * 0.72f)
                path.lineTo(radius * 1.15f, 0f)
                path.lineTo(radius * 0.25f, radius * 0.72f)
                path.lineTo(radius * 0.25f, radius * 0.32f)
                path.lineTo(-radius * 1.1f, radius * 0.32f)
                path.close()
                canvas.drawPath(path, paint)
            }
        }
        paint.clearShadowLayer()
        strokePaint.clearShadowLayer()
    }

    private fun drawCharacter(canvas: Canvas, size: Float, layer: Layer, t: Float, alpha: Int) {
        val raw = layer.colorHex.toInt()
        val accent = Color.argb(alpha, Color.red(raw), Color.green(raw), Color.blue(raw))
        val dark = Color.argb(alpha, 10, 18, 14)
        val eyeWhite = Color.argb(alpha, 238, 255, 245)

        val bounceY = when (layer.characterPose) {
            CharacterPose.BOUNCE -> -kotlin.math.abs(sin(t * 7f)) * size * 0.14f
            CharacterPose.WALK -> -kotlin.math.abs(sin(t * 9f)) * size * 0.08f
            CharacterPose.IDLE -> sin(t * 2.4f) * size * 0.025f
            CharacterPose.WAVE -> sin(t * 3.2f) * size * 0.03f
            CharacterPose.TALK -> sin(t * 4f) * size * 0.02f
        }
        val armSwing = when (layer.characterPose) {
            CharacterPose.WAVE -> sin(t * 9f) * 35f - 115f
            CharacterPose.WALK -> sin(t * 9f) * 38f
            CharacterPose.BOUNCE -> sin(t * 7f) * 28f - 40f
            CharacterPose.TALK -> sin(t * 6f) * 18f - 18f
            CharacterPose.IDLE -> sin(t * 2.2f) * 8f
        }
        val legSwing = if (layer.characterPose == CharacterPose.WALK) sin(t * 9f) * 30f else 0f
        val blink = ((t * 0.7f) % 1f) > 0.94f

        canvas.save()
        canvas.translate(0f, bounceY)

        paint.reset()
        paint.isAntiAlias = true
        strokePaint.reset()
        strokePaint.isAntiAlias = true
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND

        when (layer.characterKind) {
            CharacterKind.BOT -> {
                // Antenna
                strokePaint.color = accent
                strokePaint.strokeWidth = size * 0.06f
                applyGlow(strokePaint, accent, layer.neonGlow, size * 0.12f)
                canvas.drawLine(0f, -size * 0.62f, 0f, -size * 0.88f, strokePaint)
                paint.color = accent
                applyGlow(paint, accent, layer.neonGlow, size * 0.16f)
                canvas.drawCircle(0f, -size * 0.93f, size * 0.09f, paint)

                // Legs
                strokePaint.color = accent
                strokePaint.strokeWidth = size * 0.11f
                canvas.save()
                canvas.translate(-size * 0.18f, size * 0.42f)
                canvas.rotate(legSwing)
                canvas.drawLine(0f, 0f, 0f, size * 0.42f, strokePaint)
                canvas.restore()
                canvas.save()
                canvas.translate(size * 0.18f, size * 0.42f)
                canvas.rotate(-legSwing)
                canvas.drawLine(0f, 0f, 0f, size * 0.42f, strokePaint)
                canvas.restore()

                // Arms
                canvas.save()
                canvas.translate(-size * 0.42f, -size * 0.02f)
                canvas.rotate(-armSwing * 0.4f + 22f)
                canvas.drawLine(0f, 0f, -size * 0.28f, size * 0.26f, strokePaint)
                canvas.restore()
                canvas.save()
                canvas.translate(size * 0.42f, -size * 0.02f)
                canvas.rotate(armSwing)
                canvas.drawLine(0f, 0f, size * 0.34f, size * 0.12f, strokePaint)
                canvas.restore()

                // Torso
                paint.clearShadowLayer()
                paint.color = dark
                rect.set(-size * 0.40f, -size * 0.14f, size * 0.40f, size * 0.46f)
                canvas.drawRoundRect(rect, size * 0.14f, size * 0.14f, paint)
                strokePaint.strokeWidth = size * 0.055f
                canvas.drawRoundRect(rect, size * 0.14f, size * 0.14f, strokePaint)

                // Chest pulse bar
                val chestW = size * (0.28f + 0.1f * kotlin.math.abs(sin(t * 5f)))
                paint.color = accent
                rect.set(-chestW, size * 0.1f, chestW, size * 0.22f)
                canvas.drawRoundRect(rect, size * 0.06f, size * 0.06f, paint)

                // Head
                paint.color = dark
                rect.set(-size * 0.46f, -size * 0.68f, size * 0.46f, -size * 0.18f)
                canvas.drawRoundRect(rect, size * 0.18f, size * 0.18f, paint)
                canvas.drawRoundRect(rect, size * 0.18f, size * 0.18f, strokePaint)

                // Eyes
                paint.color = accent
                if (blink) {
                    canvas.drawLine(-size * 0.25f, -size * 0.45f, -size * 0.09f, -size * 0.45f, strokePaint)
                    canvas.drawLine(size * 0.09f, -size * 0.45f, size * 0.25f, -size * 0.45f, strokePaint)
                } else {
                    canvas.drawCircle(-size * 0.18f, -size * 0.45f, size * 0.085f, paint)
                    canvas.drawCircle(size * 0.18f, -size * 0.45f, size * 0.085f, paint)
                }
                // Talking mouth
                if (layer.characterPose == CharacterPose.TALK) {
                    val mh = size * (0.04f + 0.05f * kotlin.math.abs(sin(t * 14f)))
                    rect.set(-size * 0.16f, -size * 0.31f, size * 0.16f, -size * 0.31f + mh)
                    canvas.drawRoundRect(rect, mh, mh, paint)
                }
            }
            CharacterKind.HERO -> {
                strokePaint.color = accent
                strokePaint.strokeWidth = size * 0.095f
                applyGlow(strokePaint, accent, layer.neonGlow, size * 0.14f)

                // Head
                paint.color = dark
                canvas.drawCircle(0f, -size * 0.56f, size * 0.26f, paint)
                canvas.drawCircle(0f, -size * 0.56f, size * 0.26f, strokePaint)
                // Visor eyes
                paint.color = eyeWhite
                canvas.drawCircle(-size * 0.08f, -size * 0.58f, size * 0.045f, paint)
                canvas.drawCircle(size * 0.09f, -size * 0.58f, size * 0.045f, paint)

                // Spine
                canvas.drawLine(0f, -size * 0.30f, 0f, size * 0.26f, strokePaint)

                // Arms
                canvas.save()
                canvas.translate(0f, -size * 0.16f)
                canvas.rotate(-armSwing * 0.35f + 35f)
                canvas.drawLine(0f, 0f, -size * 0.46f, size * 0.20f, strokePaint)
                canvas.restore()

                canvas.save()
                canvas.translate(0f, -size * 0.16f)
                canvas.rotate(armSwing)
                canvas.drawLine(0f, 0f, size * 0.48f, 0f, strokePaint)
                canvas.restore()

                // Legs
                canvas.save()
                canvas.translate(0f, size * 0.26f)
                canvas.rotate(legSwing + 18f)
                canvas.drawLine(0f, 0f, -size * 0.18f, size * 0.58f, strokePaint)
                canvas.restore()
                canvas.save()
                canvas.translate(0f, size * 0.26f)
                canvas.rotate(-legSwing - 18f)
                canvas.drawLine(0f, 0f, size * 0.18f, size * 0.58f, strokePaint)
                canvas.restore()
            }
            CharacterKind.CAT -> {
                // Tail
                strokePaint.color = accent
                strokePaint.strokeWidth = size * 0.10f
                applyGlow(strokePaint, accent, layer.neonGlow, size * 0.12f)
                path.reset()
                path.moveTo(-size * 0.32f, size * 0.32f)
                val wag = sin(t * 7f) * size * 0.18f
                path.quadTo(-size * 0.85f, size * 0.18f + wag, -size * 0.72f, -size * 0.22f + wag)
                canvas.drawPath(path, strokePaint)

                // Body
                paint.color = accent
                applyGlow(paint, accent, layer.neonGlow, size * 0.12f)
                rect.set(-size * 0.42f, -size * 0.12f, size * 0.42f, size * 0.56f)
                canvas.drawRoundRect(rect, size * 0.36f, size * 0.36f, paint)

                // Head & Ears
                canvas.drawCircle(0f, -size * 0.28f, size * 0.38f, paint)
                path.reset()
                path.moveTo(-size * 0.34f, -size * 0.48f)
                path.lineTo(-size * 0.40f, -size * 0.86f)
                path.lineTo(-size * 0.08f, -size * 0.60f)
                path.close()
                canvas.drawPath(path, paint)

                path.reset()
                path.moveTo(size * 0.34f, -size * 0.48f)
                path.lineTo(size * 0.40f, -size * 0.86f)
                path.lineTo(size * 0.08f, -size * 0.60f)
                path.close()
                canvas.drawPath(path, paint)

                // Eyes
                paint.clearShadowLayer()
                paint.color = dark
                if (!blink) {
                    canvas.drawCircle(-size * 0.14f, -size * 0.30f, size * 0.068f, paint)
                    canvas.drawCircle(size * 0.14f, -size * 0.30f, size * 0.068f, paint)
                }
                // Feet
                paint.color = accent
                val step = if (layer.characterPose == CharacterPose.WALK) sin(t * 10f) * size * 0.09f else 0f
                canvas.drawCircle(-size * 0.2f + step, size * 0.58f, size * 0.11f, paint)
                canvas.drawCircle(size * 0.2f - step, size * 0.58f, size * 0.11f, paint)
            }
            CharacterKind.GHOST -> {
                paint.color = accent
                applyGlow(paint, accent, layer.neonGlow, size * 0.22f)
                val wave = sin(t * 6f) * size * 0.06f
                path.reset()
                path.moveTo(-size * 0.48f, size * 0.46f)
                path.lineTo(-size * 0.48f, -size * 0.18f)
                path.cubicTo(-size * 0.48f, -size * 0.78f, size * 0.48f, -size * 0.78f, size * 0.48f, -size * 0.18f)
                path.lineTo(size * 0.48f, size * 0.46f)
                path.quadTo(size * 0.32f, size * 0.24f + wave, size * 0.16f, size * 0.48f)
                path.quadTo(0f, size * 0.26f - wave, -size * 0.16f, size * 0.48f)
                path.quadTo(-size * 0.32f, size * 0.24f + wave, -size * 0.48f, size * 0.46f)
                path.close()
                canvas.drawPath(path, paint)

                paint.clearShadowLayer()
                paint.color = dark
                canvas.drawCircle(-size * 0.16f, -size * 0.16f, size * 0.095f, paint)
                canvas.drawCircle(size * 0.16f, -size * 0.16f, size * 0.095f, paint)
                paint.color = eyeWhite
                canvas.drawCircle(-size * 0.13f, -size * 0.19f, size * 0.035f, paint)
                canvas.drawCircle(size * 0.19f, -size * 0.19f, size * 0.035f, paint)
            }
        }
        paint.clearShadowLayer()
        strokePaint.clearShadowLayer()
        canvas.restore()
    }

    private fun drawDoodle(canvas: Canvas, width: Float, height: Float, layer: Layer, alpha: Int) {
        val base = min(width, height)
        strokePaint.reset()
        strokePaint.isAntiAlias = true
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND

        for (stroke in layer.doodles) {
            if (stroke.points.isEmpty()) continue
            val raw = stroke.colorHex.toInt()
            strokePaint.color = Color.argb(alpha, Color.red(raw), Color.green(raw), Color.blue(raw))
            strokePaint.strokeWidth = (stroke.widthRatio * base).coerceAtLeast(3f)
            applyGlow(strokePaint, strokePaint.color, layer.neonGlow, strokePaint.strokeWidth * 1.4f)

            path.reset()
            stroke.points.forEachIndexed { i, pt ->
                val sx = pt.x * width
                val sy = pt.y * height
                if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            if (stroke.points.size == 1) {
                canvas.drawCircle(stroke.points[0].x * width, stroke.points[0].y * height, strokePaint.strokeWidth / 2f, strokePaint)
            } else {
                canvas.drawPath(path, strokePaint)
            }
        }
        strokePaint.clearShadowLayer()
    }

    private fun drawImage(canvas: Canvas, targetSize: Float, layer: Layer, alpha: Int) {
        val pathStr = layer.imagePath ?: return
        val bmp = getOrLoadBitmap(pathStr) ?: return
        val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val drawW: Float
        val drawH: Float
        if (ratio >= 1f) {
            drawW = targetSize
            drawH = targetSize / ratio
        } else {
            drawH = targetSize
            drawW = targetSize * ratio
        }
        rect.set(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        paint.alpha = alpha
        canvas.drawBitmap(bmp, null, rect, paint)
    }

    private fun drawCaption(
        canvas: Canvas,
        width: Float,
        base: Float,
        layer: Layer,
        localTimeSec: Float,
        alpha: Int
    ) {
        val elapsed = (localTimeSec - layer.startTimeSec).coerceAtLeast(0f)
        val rawText = layer.captionText.ifBlank { "CAPTION" }
        val textSize = (layer.captionSizeRatio * base).coerceAtLeast(18f)

        textPaint.reset()
        textPaint.isAntiAlias = true
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = textSize

        val colorInt = layer.colorHex.toInt()
        val fg = Color.argb(alpha, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))

        var display = rawText
        var extraScale = 1f
        var extraOffsetY = 0f

        when (layer.captionStyle) {
            CaptionStyle.TYPEWRITER -> {
                val chars = ((elapsed * 14f).toInt() + 1).coerceIn(1, rawText.length)
                display = rawText.substring(0, chars)
            }
            CaptionStyle.WORD_POP -> {
                val words = rawText.split(" ").filter { it.isNotBlank() }
                if (words.isNotEmpty()) {
                    val idx = ((elapsed * 2.2f).toInt()).coerceAtMost(words.lastIndex)
                    display = words.take(idx + 1).joinToString(" ")
                    val wordFrac = (elapsed * 2.2f) % 1f
                    if (idx < words.size) {
                        extraScale = 1f + (1f - AnimationMath.applyEasing(wordFrac * 3f, EasingType.EASE_OUT)) * 0.12f
                    }
                }
            }
            CaptionStyle.BOUNCE_IN -> {
                val p = AnimationMath.applyEasing((elapsed / 0.65f).coerceIn(0f, 1f), EasingType.BOUNCE)
                extraScale = 0.6f + 0.4f * p
            }
            CaptionStyle.SLIDE_UP -> {
                val p = AnimationMath.applyEasing((elapsed / 0.45f).coerceIn(0f, 1f), EasingType.EASE_OUT)
                extraOffsetY = (1f - p) * textSize * 1.4f
            }
            CaptionStyle.NEON_GLOW -> {
                applyGlow(textPaint, fg, true, textSize * 0.45f)
            }
            CaptionStyle.GLITCH -> {
                // Draw subtle offset RGB glitch bars before main text
                val jitter = sin(elapsed * 45f) * textSize * 0.08f
                textPaint.color = Color.argb((alpha * 0.55f).toInt(), 0, 229, 255)
                canvas.drawText(display, jitter, textSize * 0.35f, textPaint)
                textPaint.color = Color.argb((alpha * 0.55f).toInt(), 255, 77, 109)
                canvas.drawText(display, -jitter, textSize * 0.35f, textPaint)
            }
        }

        // Clamp text width so long lines fit cleanly
        val maxW = width * 0.88f
        val measured = textPaint.measureText(display).coerceAtLeast(1f)
        if (measured > maxW) {
            textPaint.textSize = textSize * (maxW / measured)
        }

        canvas.save()
        canvas.translate(0f, extraOffsetY)
        canvas.scale(extraScale, extraScale)

        if (layer.captionPillBg) {
            val pillW = textPaint.measureText(display) + textPaint.textSize * 0.9f
            val pillH = textPaint.textSize * 1.55f
            paint.reset()
            paint.isAntiAlias = true
            paint.color = Color.argb((alpha * 0.78f).toInt(), 8, 16, 12)
            rect.set(-pillW / 2f, -pillH / 2f, pillW / 2f, pillH / 2f)
            canvas.drawRoundRect(rect, pillH * 0.32f, pillH * 0.32f, paint)
            strokePaint.reset()
            strokePaint.isAntiAlias = true
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = (textPaint.textSize * 0.06f).coerceAtLeast(2f)
            strokePaint.color = Color.argb((alpha * 0.55f).toInt(), Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))
            canvas.drawRoundRect(rect, pillH * 0.32f, pillH * 0.32f, strokePaint)
        }

        textPaint.color = fg
        if (layer.neonGlow && layer.captionStyle != CaptionStyle.NEON_GLOW) {
            applyGlow(textPaint, fg, true, textPaint.textSize * 0.25f)
        }
        val fm = textPaint.fontMetrics
        val baseline = -(fm.ascent + fm.descent) / 2f
        canvas.drawText(display, 0f, baseline, textPaint)
        textPaint.clearShadowLayer()
        canvas.restore()
    }

    private fun drawSelectionFrame(canvas: Canvas, width: Float, height: Float, layer: Layer, pose: LayerPose) {
        val base = min(width, height)
        val boxHalf = when (layer.type) {
            LayerType.CHARACTER -> base * 0.26f
            LayerType.SHAPE -> base * 0.19f
            LayerType.DOODLE -> base * 0.30f
            LayerType.IMAGE -> base * 0.24f
            LayerType.CAPTION -> base * 0.22f
        }
        val boxW = if (layer.type == LayerType.CAPTION) boxHalf * 1.9f else boxHalf
        val boxH = if (layer.type == LayerType.CAPTION) boxHalf * 0.65f else boxHalf

        canvas.save()
        canvas.translate(pose.x * width, pose.y * height)
        canvas.rotate(pose.rotationDeg)
        canvas.scale(pose.scale, pose.scale)

        strokePaint.reset()
        strokePaint.isAntiAlias = true
        strokePaint.style = Paint.Style.STROKE
        strokePaint.color = Color.parseColor("#00E5FF")
        strokePaint.strokeWidth = (base * 0.005f).coerceAtLeast(2f)
        strokePaint.clearShadowLayer()
        rect.set(-boxW, -boxH, boxW, boxH)
        canvas.drawRoundRect(rect, 10f, 10f, strokePaint)

        // Corner handles
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.parseColor("#00FF88")
        val r = (base * 0.015f).coerceAtLeast(6f)
        canvas.drawCircle(-boxW, -boxH, r, paint)
        canvas.drawCircle(boxW, -boxH, r, paint)
        canvas.drawCircle(-boxW, boxH, r, paint)
        canvas.drawCircle(boxW, boxH, r, paint)
        canvas.restore()
    }
}
