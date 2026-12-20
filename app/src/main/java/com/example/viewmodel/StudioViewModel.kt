package com.example.viewmodel

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VideoPromptGenerator
import com.example.data.AssetHelper
import com.example.data.PinVault
import com.example.data.ProjectRepository
import com.example.data.ProjectSerializer
import com.example.engine.AnimationMath
import com.example.engine.ExportFormat
import com.example.engine.ExportResult
import com.example.engine.VideoExporter
import com.example.model.AudioTrack
import com.example.model.CameraMotion
import com.example.model.CanvasPreset
import com.example.model.CaptionStyle
import com.example.model.CharacterKind
import com.example.model.CharacterPose
import com.example.model.DoodleStroke
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.Layer
import com.example.model.LayerType
import com.example.model.Scene
import com.example.model.ShapeKind
import com.example.model.StudioProject
import com.example.model.TransitionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class LockMode {
    CREATE, CONFIRM, UNLOCK, CHANGE_OLD, CHANGE_NEW, CHANGE_CONFIRM
}

enum class InspectorTab(val label: String) {
    SCENE("Scene"),
    ADD("Add"),
    LAYER("Layer"),
    CAMERA("Camera"),
    AUDIO("Audio")
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Encoding(val frame: Int, val total: Int, val sceneName: String, val format: ExportFormat) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

sealed interface PromptGenUiState {
    data object Idle : PromptGenUiState
    data class Generating(val charsReceived: Int, val statusText: String) : PromptGenUiState
    data object Success : PromptGenUiState
    data class Error(val message: String) : PromptGenUiState
}

data class StudioUiState(
    val isLocked: Boolean = true,
    val lockMode: LockMode = LockMode.CREATE,
    val pinError: String? = null,
    val pinShakeNonce: Int = 0,
    val projects: List<StudioProject> = emptyList(),
    val project: StudioProject = StudioProject(),
    val selectedSceneId: String = "",
    val selectedLayerId: String? = null,
    val currentTimeSec: Float = 0f,
    val isPlaying: Boolean = false,
    val activeTab: InspectorTab = InspectorTab.ADD,
    val isDoodleMode: Boolean = false,
    val brushColorHex: Long = 0xFF00FF88,
    val brushWidthRatio: Float = 0.014f,
    val autoKeyframe: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showGuides: Boolean = true,
    val exportState: ExportUiState = ExportUiState.Idle,
    val promptState: PromptGenUiState = PromptGenUiState.Idle,
    val message: String? = null
) {
    val activeScene: Scene?
        get() = project.scenes.firstOrNull { it.id == selectedSceneId } ?: project.scenes.firstOrNull()

    val activeLayer: Layer?
        get() = activeScene?.layers?.firstOrNull { it.id == selectedLayerId }

    val localTimeSec: Float
        get() {
            val scene = activeScene ?: return 0f
            val start = project.sceneStartSec(scene.id)
            return (currentTimeSec - start).coerceIn(0f, scene.durationSec)
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val pinVault = PinVault(appContext)
    private val repo = ProjectRepository(appContext)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var pendingPin: String = ""
    private var playbackJob: Job? = null
    private var exportJob: Job? = null
    private var promptJob: Job? = null
    private var autosaveJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

    private val undoStack = ArrayDeque<StudioProject>()
    private val redoStack = ArrayDeque<StudioProject>()

    init {
        val loaded = repo.loadAll()
        val first = loaded.first()
        val firstScene = first.scenes.firstOrNull()
        _uiState.value = StudioUiState(
            isLocked = true,
            lockMode = if (pinVault.hasPin()) LockMode.UNLOCK else LockMode.CREATE,
            projects = loaded,
            project = first,
            selectedSceneId = firstScene?.id ?: "",
            selectedLayerId = firstScene?.layers?.lastOrNull()?.id,
            autoKeyframe = pinVault.isAutoKeyframeEnabled()
        )
    }

    // --- PIN VAULT ---

    fun submitPin(pin: String) {
        val mode = _uiState.value.lockMode
        when (mode) {
            LockMode.CREATE -> {
                pendingPin = pin
                _uiState.update { it.copy(lockMode = LockMode.CONFIRM, pinError = null) }
            }
            LockMode.CONFIRM -> {
                if (pin == pendingPin) {
                    pinVault.setPin(pin)
                    pendingPin = ""
                    _uiState.update { it.copy(isLocked = false, lockMode = LockMode.UNLOCK, pinError = null, message = "Private PIN created") }
                } else {
                    pendingPin = ""
                    _uiState.update {
                        it.copy(
                            lockMode = LockMode.CREATE,
                            pinError = "PINs did not match. Try again.",
                            pinShakeNonce = it.pinShakeNonce + 1
                        )
                    }
                }
            }
            LockMode.UNLOCK -> {
                if (pinVault.verifyPin(pin)) {
                    _uiState.update { it.copy(isLocked = false, pinError = null) }
                } else {
                    _uiState.update {
                        it.copy(
                            pinError = "Incorrect PIN",
                            pinShakeNonce = it.pinShakeNonce + 1
                        )
                    }
                }
            }
            LockMode.CHANGE_OLD -> {
                if (pinVault.verifyPin(pin)) {
                    _uiState.update { it.copy(lockMode = LockMode.CHANGE_NEW, pinError = null) }
                } else {
                    _uiState.update {
                        it.copy(
                            pinError = "Current PIN incorrect",
                            pinShakeNonce = it.pinShakeNonce + 1
                        )
                    }
                }
            }
            LockMode.CHANGE_NEW -> {
                pendingPin = pin
                _uiState.update { it.copy(lockMode = LockMode.CHANGE_CONFIRM, pinError = null) }
            }
            LockMode.CHANGE_CONFIRM -> {
                if (pin == pendingPin) {
                    pinVault.setPin(pin)
                    pendingPin = ""
                    _uiState.update { it.copy(isLocked = false, lockMode = LockMode.UNLOCK, pinError = null, message = "PIN updated") }
                } else {
                    pendingPin = ""
                    _uiState.update {
                        it.copy(
                            lockMode = LockMode.CHANGE_NEW,
                            pinError = "PINs did not match",
                            pinShakeNonce = it.pinShakeNonce + 1
                        )
                    }
                }
            }
        }
    }

    fun lockStudio() {
        pause()
        _uiState.update { it.copy(isLocked = true, lockMode = LockMode.UNLOCK, pinError = null) }
    }

    fun startChangePin() {
        pause()
        pendingPin = ""
        _uiState.update { it.copy(isLocked = true, lockMode = LockMode.CHANGE_OLD, pinError = null) }
    }

    fun cancelPinChange() {
        if (pinVault.hasPin()) {
            _uiState.update { it.copy(isLocked = false, lockMode = LockMode.UNLOCK, pinError = null) }
        }
    }

    // --- UI STATE ---

    fun setTab(tab: InspectorTab) {
        _uiState.update { it.copy(activeTab = tab, isDoodleMode = if (tab == InspectorTab.ADD) it.isDoodleMode else false) }
    }

    fun setDoodleMode(enabled: Boolean) {
        pause()
        _uiState.update { it.copy(isDoodleMode = enabled) }
    }

    fun setBrush(colorHex: Long? = null, widthRatio: Float? = null) {
        _uiState.update {
            it.copy(
                brushColorHex = colorHex ?: it.brushColorHex,
                brushWidthRatio = widthRatio ?: it.brushWidthRatio
            )
        }
    }

    fun toggleAutoKeyframe() {
        val next = !_uiState.value.autoKeyframe
        pinVault.setAutoKeyframeEnabled(next)
        _uiState.update { it.copy(autoKeyframe = next, message = if (next) "Auto-keyframe ON" else "Auto-keyframe OFF") }
    }

    fun toggleGuides() {
        _uiState.update { it.copy(showGuides = !it.showGuides) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(message = msg) }
    }

    // --- PROJECT MUTATIONS + UNDO/REDO ---

    private fun commitProject(transform: (StudioProject) -> StudioProject, recordUndo: Boolean = true) {
        val current = _uiState.value.project
        val updated = transform(current).copy(updatedAtMs = System.currentTimeMillis())
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 30) undoStack.removeFirst()
            redoStack.clear()
        }
        val sceneStillExists = updated.scenes.any { it.id == _uiState.value.selectedSceneId }
        val nextSceneId = if (sceneStillExists) _uiState.value.selectedSceneId else updated.scenes.firstOrNull()?.id.orEmpty()
        val nextScene = updated.scenes.firstOrNull { it.id == nextSceneId }
        val layerStillExists = nextScene?.layers?.any { it.id == _uiState.value.selectedLayerId } == true

        _uiState.update {
            it.copy(
                project = updated,
                selectedSceneId = nextSceneId,
                selectedLayerId = if (layerStillExists) it.selectedLayerId else nextScene?.layers?.lastOrNull()?.id,
                currentTimeSec = it.currentTimeSec.coerceIn(0f, updated.totalDurationSec),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleAutosave(updated)
    }

    private fun scheduleAutosave(project: StudioProject) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(550)
            repo.save(project)
            _uiState.update { state ->
                val list = state.projects.toMutableList()
                val idx = list.indexOfFirst { it.id == project.id }
                if (idx >= 0) list[idx] = project else list.add(0, project)
                state.copy(projects = list.sortedByDescending { it.updatedAtMs })
            }
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.project
        val prev = undoStack.removeLast()
        redoStack.addLast(current)
        _uiState.update {
            it.copy(
                project = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                message = "Undone"
            )
        }
        scheduleAutosave(prev)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.project
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        _uiState.update {
            it.copy(
                project = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                message = "Redone"
            )
        }
        scheduleAutosave(next)
    }

    // --- PLAYBACK & AUDIO ---

    fun togglePlay() {
        if (_uiState.value.isPlaying) pause() else play()
    }

    fun play() {
        if (_uiState.value.isPlaying) return
        val state = _uiState.value
        val startTime = if (state.currentTimeSec >= state.project.totalDurationSec - 0.05f) 0f else state.currentTimeSec
        _uiState.update { it.copy(isPlaying = true, isDoodleMode = false, currentTimeSec = startTime) }
        startAudioAt(startTime)

        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive && _uiState.value.isPlaying) {
                delay(16)
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastNs = now
                val current = _uiState.value
                val total = current.project.totalDurationSec
                val nextT = current.currentTimeSec + dt
                if (nextT >= total) {
                    _uiState.update { it.copy(currentTimeSec = 0f) }
                    startAudioAt(0f)
                } else {
                    val sceneWin = current.project.sceneAt(nextT)
                    val nextSceneId = sceneWin?.scene?.id ?: current.selectedSceneId
                    _uiState.update {
                        if (nextSceneId != it.selectedSceneId) {
                            it.copy(currentTimeSec = nextT, selectedSceneId = nextSceneId)
                        } else {
                            it.copy(currentTimeSec = nextT)
                        }
                    }
                }
            }
        }
    }

    fun pause() {
        playbackJob?.cancel()
        playbackJob = null
        runCatching { mediaPlayer?.pause() }
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun seekTo(globalTimeSec: Float) {
        val total = _uiState.value.project.totalDurationSec
        val clamped = globalTimeSec.coerceIn(0f, total)
        val sceneWin = _uiState.value.project.sceneAt(clamped)
        _uiState.update {
            it.copy(
                currentTimeSec = clamped,
                selectedSceneId = sceneWin?.scene?.id ?: it.selectedSceneId
            )
        }
        if (_uiState.value.isPlaying) {
            startAudioAt(clamped)
        }
    }

    private fun startAudioAt(globalTimeSec: Float) {
        val track = _uiState.value.project.audioTrack ?: return
        if (track.muted || !File(track.localPath).exists()) {
            runCatching { mediaPlayer?.pause() }
            return
        }
        try {
            val mp = mediaPlayer ?: MediaPlayer().also { mediaPlayer = it }
            mp.reset()
            mp.setDataSource(track.localPath)
            mp.isLooping = false
            mp.prepare()
            mp.setVolume(track.volume, track.volume)
            val targetMs = ((globalTimeSec + track.offsetSec) * 1000f).toInt().coerceIn(0, mp.duration.coerceAtLeast(1))
            mp.seekTo(targetMs)
            mp.start()
        } catch (_: Exception) {
            // Audio playback optional if corrupt codec
        }
    }

    // --- CANVAS ASPECT RATIO ---

    fun setCanvasSize(preset: CanvasPreset, customW: Int = preset.width, customH: Int = preset.height) {
        val w = customW.coerceIn(320, 1920)
        val h = customH.coerceIn(320, 1920)
        commitProject({ it.copy(canvasPreset = preset, canvasWidth = w, canvasHeight = h) })
        showMessage("Canvas switched to ${preset.label} (${w}×${h})")
    }

    fun renameProject(title: String) {
        val trimmed = title.trim().ifBlank { "Untitled Studio" }
        commitProject({ it.copy(title = trimmed) })
    }

    // --- PROJECTS & JSON ---

    fun createNewProject(title: String, preset: CanvasPreset) {
        pause()
        val fresh = repo.createBlankProject(title.ifBlank { "New Cut" }, preset)
        repo.save(fresh)
        undoStack.clear()
        redoStack.clear()
        val firstScene = fresh.scenes.first()
        _uiState.update {
            it.copy(
                project = fresh,
                projects = repo.loadAll(),
                selectedSceneId = firstScene.id,
                selectedLayerId = firstScene.layers.firstOrNull()?.id,
                currentTimeSec = 0f,
                canUndo = false,
                canRedo = false,
                message = "Created '${fresh.title}'"
            )
        }
    }

    fun openProject(projectId: String) {
        pause()
        val target = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        undoStack.clear()
        redoStack.clear()
        val firstScene = target.scenes.firstOrNull()
        _uiState.update {
            it.copy(
                project = target,
                selectedSceneId = firstScene?.id.orEmpty(),
                selectedLayerId = firstScene?.layers?.lastOrNull()?.id,
                currentTimeSec = 0f,
                canUndo = false,
                canRedo = false,
                message = "Opened '${target.title}'"
            )
        }
    }

    fun deleteProject(projectId: String) {
        repo.delete(projectId)
        val all = repo.loadAll()
        val current = _uiState.value.project
        val nextProject = if (current.id == projectId) all.first() else current
        _uiState.update {
            it.copy(
                projects = all,
                project = nextProject,
                selectedSceneId = nextProject.scenes.firstOrNull()?.id.orEmpty(),
                message = "Project deleted"
            )
        }
    }

    fun exportProjectJsonToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = ProjectSerializer.toJson(_uiState.value.project, embedMedia = true)
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                showMessage("Saved .json project")
            } catch (e: Exception) {
                showMessage("Failed to save JSON: ${e.message}")
            }
        }
    }

    fun importProjectJsonFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Empty file")
                val imported = ProjectSerializer.fromJson(raw, appContext).copy(
                    id = UUID.randomUUID().toString(),
                    updatedAtMs = System.currentTimeMillis()
                )
                repo.save(imported)
                val all = repo.loadAll()
                withContext(Dispatchers.Main) {
                    pause()
                    val firstScene = imported.scenes.firstOrNull()
                    _uiState.update {
                        it.copy(
                            project = imported,
                            projects = all,
                            selectedSceneId = firstScene?.id.orEmpty(),
                            selectedLayerId = firstScene?.layers?.lastOrNull()?.id,
                            currentTimeSec = 0f,
                            message = "Loaded '${imported.title}'"
                        )
                    }
                }
            } catch (e: Exception) {
                showMessage("Invalid .json project file")
            }
        }
    }

    // --- SCENES ---

    fun selectScene(sceneId: String) {
        val scene = _uiState.value.project.scenes.firstOrNull { it.id == sceneId } ?: return
        val start = _uiState.value.project.sceneStartSec(sceneId)
        _uiState.update {
            it.copy(
                selectedSceneId = sceneId,
                selectedLayerId = scene.layers.lastOrNull()?.id,
                currentTimeSec = start
            )
        }
    }

    fun addScene() {
        val newScene = Scene(
            name = "Scene ${_uiState.value.project.scenes.size + 1}",
            durationSec = 3.5f,
            bgColorHex = 0xFF0E1D16,
            bgGradientEndHex = 0xFF050807,
            transitionIn = TransitionType.SLIDE_LEFT,
            layers = listOf(
                Layer(
                    name = "Caption",
                    type = LayerType.CAPTION,
                    captionText = "NEXT BEAT",
                    captionStyle = CaptionStyle.BOUNCE_IN,
                    endTimeSec = 3.5f,
                    keyframes = listOf(Keyframe(timeSec = 0f, x = 0.5f, y = 0.5f, scale = 0.9f))
                )
            )
        )
        commitProject({ it.copy(scenes = it.scenes + newScene) })
        selectScene(newScene.id)
        showMessage("Added ${newScene.name}")
    }

    fun duplicateActiveScene() {
        val scene = _uiState.value.activeScene ?: return
        val copy = scene.copy(
            id = UUID.randomUUID().toString(),
            name = "${scene.name} Copy",
            layers = scene.layers.map { l ->
                l.copy(id = UUID.randomUUID().toString(), keyframes = l.keyframes.map { it.copy(id = UUID.randomUUID().toString()) })
            }
        )
        commitProject({ proj ->
            val idx = proj.scenes.indexOfFirst { it.id == scene.id }
            val mut = proj.scenes.toMutableList()
            mut.add(if (idx >= 0) idx + 1 else mut.size, copy)
            proj.copy(scenes = mut)
        })
        selectScene(copy.id)
    }

    fun deleteActiveScene() {
        val scene = _uiState.value.activeScene ?: return
        if (_uiState.value.project.scenes.size <= 1) {
            showMessage("Keep at least 1 scene")
            return
        }
        commitProject({ it.copy(scenes = it.scenes.filterNot { s -> s.id == scene.id }) })
        showMessage("Scene removed")
    }

    fun moveActiveScene(delta: Int) {
        val scene = _uiState.value.activeScene ?: return
        commitProject({ proj ->
            val list = proj.scenes.toMutableList()
            val idx = list.indexOfFirst { it.id == scene.id }
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx >= 0 && idx != target) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            proj.copy(scenes = list)
        })
    }

    fun updateActiveScene(transform: (Scene) -> Scene) {
        val sceneId = _uiState.value.selectedSceneId
        commitProject({ proj ->
            proj.copy(scenes = proj.scenes.map { if (it.id == sceneId) transform(it) else it })
        }, recordUndo = false)
    }

    fun updateActiveSceneDuration(durationSec: Float) {
        val clamped = durationSec.coerceIn(1f, 15f)
        updateActiveScene { scene ->
            scene.copy(
                durationSec = clamped,
                layers = scene.layers.map { l ->
                    if (l.endTimeSec >= scene.durationSec - 0.1f) l.copy(endTimeSec = clamped) else l
                }
            )
        }
    }

    fun updateActiveCamera(transform: (CameraMotion) -> CameraMotion) {
        updateActiveScene { it.copy(camera = transform(it.camera)) }
    }

    // --- LAYERS ---

    fun selectLayer(layerId: String?) {
        _uiState.update { it.copy(selectedLayerId = layerId) }
    }

    private fun addLayerToActiveScene(layer: Layer) {
        val sceneId = _uiState.value.activeScene?.id ?: return
        commitProject({ proj ->
            proj.copy(scenes = proj.scenes.map { s ->
                if (s.id == sceneId) s.copy(layers = s.layers + layer) else s
            })
        })
        _uiState.update { it.copy(selectedLayerId = layer.id, activeTab = InspectorTab.LAYER, isDoodleMode = false) }
    }

    fun addCharacter(kind: CharacterKind) {
        val scene = _uiState.value.activeScene ?: return
        val localT = _uiState.value.localTimeSec
        val layer = Layer(
            name = kind.label,
            type = LayerType.CHARACTER,
            characterKind = kind,
            characterPose = CharacterPose.WAVE,
            colorHex = _uiState.value.brushColorHex,
            startTimeSec = 0f,
            endTimeSec = scene.durationSec,
            keyframes = listOf(Keyframe(timeSec = localT, x = 0.5f, y = 0.5f, scale = 1f))
        )
        addLayerToActiveScene(layer)
    }

    fun addShape(kind: ShapeKind) {
        val scene = _uiState.value.activeScene ?: return
        val localT = _uiState.value.localTimeSec
        val layer = Layer(
            name = kind.label,
            type = LayerType.SHAPE,
            shapeKind = kind,
            colorHex = _uiState.value.brushColorHex,
            startTimeSec = 0f,
            endTimeSec = scene.durationSec,
            keyframes = listOf(Keyframe(timeSec = localT, x = 0.5f, y = 0.45f, scale = 1f))
        )
        addLayerToActiveScene(layer)
    }

    fun addCaption(text: String = "KINETIC TEXT", style: CaptionStyle = CaptionStyle.WORD_POP) {
        val scene = _uiState.value.activeScene ?: return
        val localT = _uiState.value.localTimeSec
        val layer = Layer(
            name = "Caption",
            type = LayerType.CAPTION,
            captionText = text,
            captionStyle = style,
            colorHex = 0xFF00FF88,
            startTimeSec = localT.coerceAtMost(scene.durationSec - 0.5f).coerceAtLeast(0f),
            endTimeSec = scene.durationSec,
            keyframes = listOf(Keyframe(timeSec = localT, x = 0.5f, y = 0.72f, scale = 1f))
        )
        addLayerToActiveScene(layer)
    }

    fun addDoodleStroke(stroke: DoodleStroke) {
        if (stroke.points.size < 2) return
        val scene = _uiState.value.activeScene ?: return
        val selected = _uiState.value.activeLayer
        // Normalize stroke centered around (0.5, 0.5) if creating new layer
        if (selected != null && selected.type == LayerType.DOODLE && !selected.locked) {
            val pose = AnimationMath.evaluateLayerPose(selected, _uiState.value.localTimeSec)
            val relPoints = stroke.points.map {
                com.example.model.DoodlePoint((it.x - pose.x) / pose.scale.coerceAtLeast(0.1f), (it.y - pose.y) / pose.scale.coerceAtLeast(0.1f))
            }
            updateActiveLayer(transform = { l -> l.copy(doodles = l.doodles + stroke.copy(points = relPoints)) })
        } else {
            val relPoints = stroke.points.map { com.example.model.DoodlePoint(it.x - 0.5f, it.y - 0.5f) }
            val layer = Layer(
                name = "Doodle",
                type = LayerType.DOODLE,
                colorHex = stroke.colorHex,
                neonGlow = true,
                startTimeSec = 0f,
                endTimeSec = scene.durationSec,
                doodles = listOf(stroke.copy(points = relPoints)),
                keyframes = listOf(Keyframe(timeSec = 0f, x = 0.5f, y = 0.5f, scale = 1f))
            )
            commitProject({ proj ->
                proj.copy(scenes = proj.scenes.map { s ->
                    if (s.id == scene.id) s.copy(layers = s.layers + layer) else s
                })
            })
            _uiState.update { it.copy(selectedLayerId = layer.id) }
        }
    }

    fun importImageLayer(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val path = AssetHelper.importImage(appContext, uri)
            withContext(Dispatchers.Main) {
                if (path == null) {
                    showMessage("Could not load image")
                    return@withContext
                }
                val scene = _uiState.value.activeScene ?: return@withContext
                val layer = Layer(
                    name = "Photo Layer",
                    type = LayerType.IMAGE,
                    imagePath = path,
                    neonGlow = false,
                    startTimeSec = 0f,
                    endTimeSec = scene.durationSec,
                    keyframes = listOf(Keyframe(timeSec = 0f, x = 0.5f, y = 0.5f, scale = 1f))
                )
                addLayerToActiveScene(layer)
                showMessage("Image added to scene")
            }
        }
    }

    fun updateActiveLayer(transform: (Layer) -> Layer, recordUndo: Boolean = false) {
        val sceneId = _uiState.value.selectedSceneId
        val layerId = _uiState.value.selectedLayerId ?: return
        commitProject({ proj ->
            proj.copy(scenes = proj.scenes.map { s ->
                if (s.id == sceneId) {
                    s.copy(layers = s.layers.map { l -> if (l.id == layerId) transform(l) else l })
                } else s
            })
        }, recordUndo = recordUndo)
    }

    fun duplicateActiveLayer() {
        val layer = _uiState.value.activeLayer ?: return
        val copy = layer.copy(
            id = UUID.randomUUID().toString(),
            name = "${layer.name} Copy",
            keyframes = layer.keyframes.map {
                it.copy(id = UUID.randomUUID().toString(), x = (it.x + 0.05f).coerceAtMost(0.95f), y = (it.y + 0.04f).coerceAtMost(0.95f))
            }
        )
        addLayerToActiveScene(copy)
    }

    fun deleteActiveLayer() {
        val sceneId = _uiState.value.selectedSceneId
        val layerId = _uiState.value.selectedLayerId ?: return
        commitProject({ proj ->
            proj.copy(scenes = proj.scenes.map { s ->
                if (s.id == sceneId) s.copy(layers = s.layers.filterNot { it.id == layerId }) else s
            })
        })
        showMessage("Layer deleted")
    }

    fun reorderActiveLayer(delta: Int) {
        val sceneId = _uiState.value.selectedSceneId
        val layerId = _uiState.value.selectedLayerId ?: return
        commitProject({ proj ->
            proj.copy(scenes = proj.scenes.map { s ->
                if (s.id != sceneId) return@map s
                val list = s.layers.toMutableList()
                val idx = list.indexOfFirst { it.id == layerId }
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (idx >= 0 && idx != target) {
                    val item = list.removeAt(idx)
                    list.add(target, item)
                }
                s.copy(layers = list)
            })
        })
    }

    // --- KEYFRAMES & CANVAS TRANSFORM ---

    fun transformSelectedLayerOnCanvas(dxNorm: Float, dyNorm: Float, zoomMul: Float, rotDelta: Float) {
        val layer = _uiState.value.activeLayer ?: return
        if (layer.locked) return
        val localT = _uiState.value.localTimeSec
        val currentPose = AnimationMath.evaluateLayerPose(layer, localT)
        val nx = (currentPose.x + dxNorm).coerceIn(-0.1f, 1.1f)
        val ny = (currentPose.y + dyNorm).coerceIn(-0.1f, 1.1f)
        val ns = (currentPose.scale * zoomMul).coerceIn(0.2f, 4.5f)
        val nr = currentPose.rotationDeg + rotDelta

        updateActiveLayer({ l ->
            val updatedKfs = if (_uiState.value.autoKeyframe || l.keyframes.size <= 1) {
                if (_uiState.value.autoKeyframe) {
                    AnimationMath.upsertKeyframe(l.keyframes, localT, nx, ny, ns, nr, currentPose.opacity)
                } else {
                    val k0 = l.keyframes.first()
                    listOf(k0.copy(x = nx, y = ny, scale = ns, rotationDeg = nr))
                }
            } else {
                AnimationMath.upsertKeyframe(l.keyframes, localT, nx, ny, ns, nr, currentPose.opacity)
            }
            l.copy(keyframes = updatedKfs)
        }, recordUndo = false)
    }

    fun addOrUpdateKeyframeAtPlayhead(easing: EasingType = EasingType.EASE_IN_OUT) {
        val layer = _uiState.value.activeLayer ?: return
        val localT = _uiState.value.localTimeSec
        val pose = AnimationMath.evaluateLayerPose(layer, localT)
        updateActiveLayer({ l ->
            l.copy(
                keyframes = AnimationMath.upsertKeyframe(
                    keyframes = l.keyframes,
                    timeSec = localT,
                    x = pose.x,
                    y = pose.y,
                    scale = pose.scale,
                    rotationDeg = pose.rotationDeg,
                    opacity = pose.opacity,
                    easing = easing
                )
            )
        }, recordUndo = true)
        showMessage("Keyframe set @ ${AnimationMath.formatTimecode(localT)}")
    }

    fun deleteKeyframe(kfId: String) {
        val layer = _uiState.value.activeLayer ?: return
        if (layer.keyframes.size <= 1) {
            showMessage("Layer needs at least 1 keyframe")
            return
        }
        updateActiveLayer({ l -> l.copy(keyframes = l.keyframes.filterNot { it.id == kfId }) }, recordUndo = true)
    }

    fun updateLayerPoseProperty(scale: Float? = null, rotation: Float? = null, opacity: Float? = null, easing: EasingType? = null) {
        val layer = _uiState.value.activeLayer ?: return
        val localT = _uiState.value.localTimeSec
        val pose = AnimationMath.evaluateLayerPose(layer, localT)
        val existing = layer.keyframes.minByOrNull { kotlin.math.abs(it.timeSec - localT) }
        updateActiveLayer({ l ->
            l.copy(
                keyframes = AnimationMath.upsertKeyframe(
                    keyframes = l.keyframes,
                    timeSec = localT,
                    x = pose.x,
                    y = pose.y,
                    scale = scale ?: pose.scale,
                    rotationDeg = rotation ?: pose.rotationDeg,
                    opacity = opacity ?: pose.opacity,
                    easing = easing ?: existing?.easing ?: EasingType.EASE_IN_OUT
                )
            )
        })
    }

    fun jumpKeyframe(forward: Boolean) {
        val layer = _uiState.value.activeLayer ?: return
        val scene = _uiState.value.activeScene ?: return
        val start = _uiState.value.project.sceneStartSec(scene.id)
        val localT = _uiState.value.localTimeSec
        val sorted = layer.keyframes.sortedBy { it.timeSec }
        val target = if (forward) {
            sorted.firstOrNull { it.timeSec > localT + 0.05f }
        } else {
            sorted.lastOrNull { it.timeSec < localT - 0.05f }
        }
        target?.let { seekTo(start + it.timeSec) }
    }

    // --- AUDIO ---

    fun importAudioTrack(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val imported = AssetHelper.importAudio(appContext, uri)
            withContext(Dispatchers.Main) {
                if (imported == null) {
                    showMessage("Could not load audio file")
                    return@withContext
                }
                val (name, path) = imported
                commitProject({
                    it.copy(audioTrack = AudioTrack(displayName = name, localPath = path))
                })
                showMessage("Audio attached: $name")
            }
        }
    }

    fun updateAudioTrack(transform: (AudioTrack) -> AudioTrack) {
        commitProject({ proj ->
            val current = proj.audioTrack ?: return@commitProject proj
            val updated = transform(current)
            if (updated.muted) runCatching { mediaPlayer?.setVolume(0f, 0f) }
            else runCatching { mediaPlayer?.setVolume(updated.volume, updated.volume) }
            proj.copy(audioTrack = updated)
        }, recordUndo = false)
    }

    fun removeAudioTrack() {
        runCatching { mediaPlayer?.stop() }
        commitProject({ it.copy(audioTrack = null) })
        showMessage("Audio removed")
    }

    // --- VIDEO EXPORT (.WEBM / .MP4) ---

    fun startExport(format: ExportFormat, fps: Int, scaleFactor: Float) {
        pause()
        val proj = _uiState.value.project
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update { it.copy(exportState = ExportUiState.Encoding(0, (proj.totalDurationSec * fps).toInt().coerceAtLeast(1), proj.scenes.firstOrNull()?.name ?: "Scene", format)) }
            try {
                val result = VideoExporter.exportVideo(
                    context = appContext,
                    project = proj,
                    requestedFormat = format,
                    fps = fps,
                    scaleFactor = scaleFactor
                ) { frame, total, sceneName ->
                    _uiState.update {
                        it.copy(exportState = ExportUiState.Encoding(frame, total, sceneName, format))
                    }
                }
                _uiState.update { it.copy(exportState = ExportUiState.Success(result)) }
            } catch (_: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(exportState = ExportUiState.Idle, message = "Export cancelled") }
            } catch (e: Exception) {
                _uiState.update { it.copy(exportState = ExportUiState.Error(e.message ?: "Encoding failed")) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
    }

    fun resetExportState() {
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun saveExportedFileToUri(sourceFile: File, destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                appContext.contentResolver.openOutputStream(destUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                showMessage("Video saved to device")
            } catch (e: Exception) {
                showMessage("Save failed: ${e.message}")
            }
        }
    }

    // --- AI PROMPT TO VIDEO (FIREBASE AI LOGIC) ---

    fun generateVideoFromPrompt(prompt: String, preset: CanvasPreset, sceneCount: Int) {
        pause()
        promptJob?.cancel()
        promptJob = viewModelScope.launch {
            _uiState.update {
                it.copy(promptState = PromptGenUiState.Generating(0, "Connecting to Gemini…"))
            }
            try {
                val generated = VideoPromptGenerator.generateProject(
                    userPrompt = prompt,
                    preset = preset,
                    sceneCount = sceneCount
                ) { chars, status ->
                    _uiState.update {
                        it.copy(promptState = PromptGenUiState.Generating(chars, status))
                    }
                }
                repo.save(generated)
                val all = repo.loadAll()
                val firstScene = generated.scenes.firstOrNull()
                undoStack.clear()
                redoStack.clear()
                _uiState.update {
                    it.copy(
                        project = generated,
                        projects = all,
                        selectedSceneId = firstScene?.id.orEmpty(),
                        selectedLayerId = firstScene?.layers?.lastOrNull()?.id,
                        currentTimeSec = 0f,
                        canUndo = false,
                        canRedo = false,
                        isDoodleMode = false,
                        promptState = PromptGenUiState.Success,
                        message = "Created '${generated.title}' (${generated.scenes.size} scenes)"
                    )
                }
                play()
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                Log.e("StudioViewModel", "Prompt video generation timed out", e)
                _uiState.update {
                    it.copy(promptState = PromptGenUiState.Error("Generation timed out. Please try a shorter prompt."))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(promptState = PromptGenUiState.Idle) }
                throw e
            } catch (e: Exception) {
                Log.e("StudioViewModel", "Prompt video generation failed", e)
                _uiState.update {
                    it.copy(promptState = PromptGenUiState.Error(e.localizedMessage ?: "Failed to generate video."))
                }
            }
        }
    }

    fun cancelPromptGeneration() {
        promptJob?.cancel()
        promptJob = null
        _uiState.update { it.copy(promptState = PromptGenUiState.Idle) }
    }

    fun resetPromptState() {
        _uiState.update { it.copy(promptState = PromptGenUiState.Idle) }
    }

    override fun onCleared() {
        super.onCleared()
        playbackJob?.cancel()
        exportJob?.cancel()
        promptJob?.cancel()
        autosaveJob?.cancel()
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }
}
