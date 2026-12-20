package com.example.data

import android.content.Context
import android.util.Base64
import com.example.model.AudioTrack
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object ProjectSerializer {

    fun toJson(project: StudioProject, embedMedia: Boolean = false): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("id", project.id)
        root.put("title", project.title)
        root.put("updatedAtMs", project.updatedAtMs)
        root.put("canvasPreset", project.canvasPreset.name)
        root.put("canvasWidth", project.canvasWidth)
        root.put("canvasHeight", project.canvasHeight)
        root.put("fps", project.fps)

        val scenesArr = JSONArray()
        for (scene in project.scenes) {
            scenesArr.put(sceneToJson(scene, embedMedia))
        }
        root.put("scenes", scenesArr)

        project.audioTrack?.let { audio ->
            val audioObj = JSONObject()
            audioObj.put("id", audio.id)
            audioObj.put("displayName", audio.displayName)
            audioObj.put("localPath", audio.localPath)
            audioObj.put("volume", audio.volume.toDouble())
            audioObj.put("offsetSec", audio.offsetSec.toDouble())
            audioObj.put("muted", audio.muted)
            root.put("audioTrack", audioObj)
        }
        return root.toString(2)
    }

    fun fromJson(json: String, context: Context): StudioProject {
        val root = JSONObject(json)
        val preset = enumOrDefault(root.optString("canvasPreset"), CanvasPreset.VERTICAL)
        val scenesArr = root.optJSONArray("scenes") ?: JSONArray()
        val scenes = buildList {
            for (i in 0 until scenesArr.length()) {
                val obj = scenesArr.optJSONObject(i) ?: continue
                add(sceneFromJson(obj, context))
            }
        }
        val audio = root.optJSONObject("audioTrack")?.let { a ->
            val path = a.optString("localPath")
            if (path.isNotBlank() && File(path).exists()) {
                AudioTrack(
                    id = a.optString("id", UUID.randomUUID().toString()),
                    displayName = a.optString("displayName", "Audio Track"),
                    localPath = path,
                    volume = a.optDouble("volume", 0.85).toFloat(),
                    offsetSec = a.optDouble("offsetSec", 0.0).toFloat(),
                    muted = a.optBoolean("muted", false)
                )
            } else null
        }

        return StudioProject(
            id = root.optString("id", UUID.randomUUID().toString()),
            title = root.optString("title", "Imported Studio"),
            updatedAtMs = root.optLong("updatedAtMs", System.currentTimeMillis()),
            canvasPreset = preset,
            canvasWidth = root.optInt("canvasWidth", preset.width).coerceIn(240, 2160),
            canvasHeight = root.optInt("canvasHeight", preset.height).coerceIn(240, 2160),
            fps = root.optInt("fps", 30).coerceIn(12, 60),
            scenes = scenes.ifEmpty {
                listOf(Scene(name = "Scene 1", durationSec = 4f))
            },
            audioTrack = audio
        )
    }

    private fun sceneToJson(scene: Scene, embedMedia: Boolean): JSONObject {
        val obj = JSONObject()
        obj.put("id", scene.id)
        obj.put("name", scene.name)
        obj.put("durationSec", scene.durationSec.toDouble())
        obj.put("bgColorHex", scene.bgColorHex)
        obj.put("bgGradientEndHex", scene.bgGradientEndHex)
        obj.put("showGrid", scene.showGrid)
        obj.put("transitionIn", scene.transitionIn.name)
        obj.put("transitionDurationSec", scene.transitionDurationSec.toDouble())

        val cam = JSONObject()
        cam.put("zoomStart", scene.camera.zoomStart.toDouble())
        cam.put("zoomEnd", scene.camera.zoomEnd.toDouble())
        cam.put("panXStart", scene.camera.panXStart.toDouble())
        cam.put("panXEnd", scene.camera.panXEnd.toDouble())
        cam.put("panYStart", scene.camera.panYStart.toDouble())
        cam.put("panYEnd", scene.camera.panYEnd.toDouble())
        cam.put("shakeIntensity", scene.camera.shakeIntensity.toDouble())
        obj.put("camera", cam)

        val layersArr = JSONArray()
        for (layer in scene.layers) {
            layersArr.put(layerToJson(layer, embedMedia))
        }
        obj.put("layers", layersArr)
        return obj
    }

    private fun sceneFromJson(obj: JSONObject, context: Context): Scene {
        val camObj = obj.optJSONObject("camera")
        val cam = if (camObj != null) {
            CameraMotion(
                zoomStart = camObj.optDouble("zoomStart", 1.0).toFloat(),
                zoomEnd = camObj.optDouble("zoomEnd", 1.0).toFloat(),
                panXStart = camObj.optDouble("panXStart", 0.0).toFloat(),
                panXEnd = camObj.optDouble("panXEnd", 0.0).toFloat(),
                panYStart = camObj.optDouble("panYStart", 0.0).toFloat(),
                panYEnd = camObj.optDouble("panYEnd", 0.0).toFloat(),
                shakeIntensity = camObj.optDouble("shakeIntensity", 0.0).toFloat()
            )
        } else CameraMotion()

        val layersArr = obj.optJSONArray("layers") ?: JSONArray()
        val layers = buildList {
            for (i in 0 until layersArr.length()) {
                val lObj = layersArr.optJSONObject(i) ?: continue
                add(layerFromJson(lObj, context))
            }
        }

        return Scene(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Scene"),
            durationSec = obj.optDouble("durationSec", 4.0).toFloat().coerceIn(0.8f, 30f),
            bgColorHex = obj.optLong("bgColorHex", 0xFF0B1410),
            bgGradientEndHex = obj.optLong("bgGradientEndHex", 0xFF050807),
            showGrid = obj.optBoolean("showGrid", true),
            transitionIn = enumOrDefault(obj.optString("transitionIn"), TransitionType.FADE),
            transitionDurationSec = obj.optDouble("transitionDurationSec", 0.45).toFloat(),
            camera = cam,
            layers = layers
        )
    }

    private fun layerToJson(layer: Layer, embedMedia: Boolean): JSONObject {
        val obj = JSONObject()
        obj.put("id", layer.id)
        obj.put("name", layer.name)
        obj.put("type", layer.type.name)
        obj.put("visible", layer.visible)
        obj.put("locked", layer.locked)
        obj.put("colorHex", layer.colorHex)
        obj.put("strokeColorHex", layer.strokeColorHex)
        obj.put("neonGlow", layer.neonGlow)
        obj.put("startTimeSec", layer.startTimeSec.toDouble())
        obj.put("endTimeSec", layer.endTimeSec.toDouble())
        obj.put("characterKind", layer.characterKind.name)
        obj.put("characterPose", layer.characterPose.name)
        obj.put("shapeKind", layer.shapeKind.name)
        obj.put("captionText", layer.captionText)
        obj.put("captionStyle", layer.captionStyle.name)
        obj.put("captionSizeRatio", layer.captionSizeRatio.toDouble())
        obj.put("captionPillBg", layer.captionPillBg)
        layer.imagePath?.let { path ->
            obj.put("imagePath", path)
            if (embedMedia) {
                val file = File(path)
                if (file.exists() && file.length() < 3_500_000L) {
                    val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    obj.put("imageBase64", b64)
                }
            }
        }

        val doodlesArr = JSONArray()
        for (stroke in layer.doodles) {
            val sObj = JSONObject()
            sObj.put("colorHex", stroke.colorHex)
            sObj.put("widthRatio", stroke.widthRatio.toDouble())
            val ptsArr = JSONArray()
            for (pt in stroke.points) {
                val pObj = JSONObject()
                pObj.put("x", pt.x.toDouble())
                pObj.put("y", pt.y.toDouble())
                ptsArr.put(pObj)
            }
            sObj.put("points", ptsArr)
            doodlesArr.put(sObj)
        }
        obj.put("doodles", doodlesArr)

        val kfsArr = JSONArray()
        for (kf in layer.keyframes) {
            val kObj = JSONObject()
            kObj.put("id", kf.id)
            kObj.put("timeSec", kf.timeSec.toDouble())
            kObj.put("x", kf.x.toDouble())
            kObj.put("y", kf.y.toDouble())
            kObj.put("scale", kf.scale.toDouble())
            kObj.put("rotationDeg", kf.rotationDeg.toDouble())
            kObj.put("opacity", kf.opacity.toDouble())
            kObj.put("easing", kf.easing.name)
            kfsArr.put(kObj)
        }
        obj.put("keyframes", kfsArr)
        return obj
    }

    private fun layerFromJson(obj: JSONObject, context: Context): Layer {
        var imgPath: String? = obj.optString("imagePath").takeIf { it.isNotBlank() }
        val imgB64 = obj.optString("imageBase64").takeIf { it.isNotBlank() }
        if (imgB64 != null && (imgPath == null || !File(imgPath).exists())) {
            try {
                val bytes = Base64.decode(imgB64, Base64.NO_WRAP)
                val assetsDir = File(context.filesDir, "assets").apply { mkdirs() }
                val out = File(assetsDir, "imp_${UUID.randomUUID().toString().take(8)}.png")
                out.writeBytes(bytes)
                imgPath = out.absolutePath
            } catch (_: Exception) {
                imgPath = null
            }
        }

        val doodlesArr = obj.optJSONArray("doodles") ?: JSONArray()
        val doodles = buildList {
            for (i in 0 until doodlesArr.length()) {
                val sObj = doodlesArr.optJSONObject(i) ?: continue
                val ptsArr = sObj.optJSONArray("points") ?: JSONArray()
                val pts = buildList {
                    for (j in 0 until ptsArr.length()) {
                        val pObj = ptsArr.optJSONObject(j) ?: continue
                        add(DoodlePoint(pObj.optDouble("x", 0.0).toFloat(), pObj.optDouble("y", 0.0).toFloat()))
                    }
                }
                if (pts.isNotEmpty()) {
                    add(
                        DoodleStroke(
                            points = pts,
                            colorHex = sObj.optLong("colorHex", 0xFF00FF88),
                            widthRatio = sObj.optDouble("widthRatio", 0.012).toFloat()
                        )
                    )
                }
            }
        }

        val kfsArr = obj.optJSONArray("keyframes") ?: JSONArray()
        val kfs = buildList {
            for (i in 0 until kfsArr.length()) {
                val kObj = kfsArr.optJSONObject(i) ?: continue
                add(
                    Keyframe(
                        id = kObj.optString("id", UUID.randomUUID().toString()),
                        timeSec = kObj.optDouble("timeSec", 0.0).toFloat(),
                        x = kObj.optDouble("x", 0.5).toFloat(),
                        y = kObj.optDouble("y", 0.5).toFloat(),
                        scale = kObj.optDouble("scale", 1.0).toFloat(),
                        rotationDeg = kObj.optDouble("rotationDeg", 0.0).toFloat(),
                        opacity = kObj.optDouble("opacity", 1.0).toFloat(),
                        easing = enumOrDefault(kObj.optString("easing"), EasingType.EASE_IN_OUT)
                    )
                )
            }
        }.ifEmpty { listOf(Keyframe(timeSec = 0f, x = 0.5f, y = 0.5f)) }

        return Layer(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Layer"),
            type = enumOrDefault(obj.optString("type"), LayerType.SHAPE),
            visible = obj.optBoolean("visible", true),
            locked = obj.optBoolean("locked", false),
            colorHex = obj.optLong("colorHex", 0xFF00FF88),
            strokeColorHex = obj.optLong("strokeColorHex", 0xFF04140B),
            neonGlow = obj.optBoolean("neonGlow", true),
            startTimeSec = obj.optDouble("startTimeSec", 0.0).toFloat(),
            endTimeSec = obj.optDouble("endTimeSec", 4.0).toFloat(),
            characterKind = enumOrDefault(obj.optString("characterKind"), CharacterKind.BOT),
            characterPose = enumOrDefault(obj.optString("characterPose"), CharacterPose.WAVE),
            shapeKind = enumOrDefault(obj.optString("shapeKind"), ShapeKind.CIRCLE),
            captionText = obj.optString("captionText", "MAKE IT MOVE"),
            captionStyle = enumOrDefault(obj.optString("captionStyle"), CaptionStyle.WORD_POP),
            captionSizeRatio = obj.optDouble("captionSizeRatio", 0.068).toFloat(),
            captionPillBg = obj.optBoolean("captionPillBg", true),
            imagePath = imgPath,
            doodles = doodles,
            keyframes = kfs
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, fallback: T): T {
        if (value.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(value)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
