package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.engine.AnimationMath
import com.example.engine.ExportFormat
import com.example.ui.components.AddInspectorPanel
import com.example.ui.components.AudioInspectorPanel
import com.example.ui.components.CameraInspectorPanel
import com.example.ui.components.CanvasSizeDialog
import com.example.ui.components.ExportVideoDialog
import com.example.ui.components.LayerInspectorPanel
import com.example.ui.components.ProjectsDialog
import com.example.ui.components.PromptToVideoDialog
import com.example.ui.components.SceneInspectorPanel
import com.example.ui.components.StageViewport
import com.example.ui.components.StudioSettingsDialog
import com.example.ui.components.TimelineBar
import com.example.ui.theme.KeyframeAmber
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.PromptGenUiState
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel
import java.io.File

@Composable
fun StudioScreen(
    state: StudioUiState,
    vm: StudioViewModel
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    BackHandler(enabled = state.isDoodleMode) { vm.setDoodleMode(false) }

    var showSizeDialog by remember { mutableStateOf(false) }
    var showProjectsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showPromptDialog by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    // Zero-permission Photo Picker
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.importImageLayer(uri)
    }

    // Zero-permission SAF Audio Picker
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importAudioTrack(uri)
    }

    // SAF JSON Export / Import
    val jsonSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportProjectJsonToUri(uri)
    }
    val jsonOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importProjectJsonFromUri(uri)
    }

    // SAF Video Save As (.webm / .mp4)
    val webmSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/webm")
    ) { uri ->
        val file = pendingSaveFile
        if (uri != null && file != null) vm.saveExportedFileToUri(file, uri)
        pendingSaveFile = null
    }
    val mp4SaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        val file = pendingSaveFile
        if (uri != null && file != null) vm.saveExportedFileToUri(file, uri)
        pendingSaveFile = null
    }

    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    LaunchedEffect(state.promptState) {
        if (state.promptState is PromptGenUiState.Success) {
            showPromptDialog = false
            vm.resetPromptState()
        }
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = StudioSurfaceElevated,
                    contentColor = NeonGreen
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ObsidianVoid)
        ) {
            val isWide = maxWidth >= 700.dp

            if (isWide) {
                // Tablet / Landscape split studio layout
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioTopBar(
                        projectTitle = state.project.title,
                        onProjects = { showProjectsDialog = true },
                        onPromptVideo = {
                            vm.resetPromptState()
                            showPromptDialog = true
                        },
                        onSettings = { showSettingsDialog = true },
                        onLock = vm::lockStudio,
                        onExport = {
                            vm.resetExportState()
                            showExportDialog = true
                        }
                    )
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1.2f).fillMaxHeight()) {
                            StageViewport(
                                project = state.project,
                                globalTimeSec = state.currentTimeSec,
                                selectedLayerId = state.selectedLayerId,
                                isPlaying = state.isPlaying,
                                isDoodleMode = state.isDoodleMode,
                                brushColorHex = state.brushColorHex,
                                brushWidthRatio = state.brushWidthRatio,
                                showGuides = state.showGuides,
                                onSelectLayer = vm::selectLayer,
                                onTransformLayer = vm::transformSelectedLayerOnCanvas,
                                onAddDoodleStroke = vm::addDoodleStroke,
                                onAspectRatioClick = { showSizeDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            TransportStrip(state = state, vm = vm)
                            TimelineBar(
                                project = state.project,
                                selectedSceneId = state.selectedSceneId,
                                selectedLayer = state.activeLayer,
                                globalTimeSec = state.currentTimeSec,
                                onSeek = vm::seekTo,
                                onSelectScene = vm::selectScene,
                                onAddScene = vm::addScene
                            )
                        }
                        Surface(
                            color = StudioSurface,
                            modifier = Modifier
                                .weight(0.8f)
                                .fillMaxHeight()
                                .border(1.dp, StudioHairline.copy(alpha = 0.7f))
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                InspectorTabBar(activeTab = state.activeTab, onSelectTab = vm::setTab)
                                Box(modifier = Modifier.weight(1f)) {
                                    InspectorBody(
                                        state = state,
                                        vm = vm,
                                        onPickImage = {
                                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        onPickAudio = {
                                            audioPicker.launch(arrayOf("audio/*"))
                                        },
                                        onPromptVideo = {
                                            vm.resetPromptState()
                                            showPromptDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Handheld Vertical Studio Layout
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioTopBar(
                        projectTitle = state.project.title,
                        onProjects = { showProjectsDialog = true },
                        onPromptVideo = {
                            vm.resetPromptState()
                            showPromptDialog = true
                        },
                        onSettings = { showSettingsDialog = true },
                        onLock = vm::lockStudio,
                        onExport = {
                            vm.resetExportState()
                            showExportDialog = true
                        }
                    )

                    StageViewport(
                        project = state.project,
                        globalTimeSec = state.currentTimeSec,
                        selectedLayerId = state.selectedLayerId,
                        isPlaying = state.isPlaying,
                        isDoodleMode = state.isDoodleMode,
                        brushColorHex = state.brushColorHex,
                        brushWidthRatio = state.brushWidthRatio,
                        showGuides = state.showGuides,
                        onSelectLayer = vm::selectLayer,
                        onTransformLayer = vm::transformSelectedLayerOnCanvas,
                        onAddDoodleStroke = vm::addDoodleStroke,
                        onAspectRatioClick = { showSizeDialog = true },
                        modifier = Modifier.weight(1f)
                    )

                    TransportStrip(state = state, vm = vm)

                    TimelineBar(
                        project = state.project,
                        selectedSceneId = state.selectedSceneId,
                        selectedLayer = state.activeLayer,
                        globalTimeSec = state.currentTimeSec,
                        onSeek = vm::seekTo,
                        onSelectScene = vm::selectScene,
                        onAddScene = vm::addScene
                    )

                    // Compact Docked Inspector Drawer
                    Surface(
                        color = StudioSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                            .navigationBarsPadding()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                InspectorBody(
                                    state = state,
                                    vm = vm,
                                    onPickImage = {
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onPickAudio = {
                                        audioPicker.launch(arrayOf("audio/*"))
                                    },
                                    onPromptVideo = {
                                        vm.resetPromptState()
                                        showPromptDialog = true
                                    }
                                )
                            }
                            InspectorTabBar(activeTab = state.activeTab, onSelectTab = vm::setTab)
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showSizeDialog) {
        CanvasSizeDialog(
            currentPreset = state.project.canvasPreset,
            currentW = state.project.canvasWidth,
            currentH = state.project.canvasHeight,
            onApply = vm::setCanvasSize,
            onDismiss = { showSizeDialog = false }
        )
    }

    if (showProjectsDialog) {
        ProjectsDialog(
            activeProject = state.project,
            projects = state.projects,
            onOpen = vm::openProject,
            onCreateNew = vm::createNewProject,
            onDelete = vm::deleteProject,
            onExportJson = {
                val safe = state.project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "project" }
                jsonSaveLauncher.launch("$safe.json")
            },
            onImportJson = {
                jsonOpenLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { showProjectsDialog = false }
        )
    }

    if (showExportDialog) {
        ExportVideoDialog(
            project = state.project,
            exportState = state.exportState,
            onStartExport = vm::startExport,
            onCancelExport = vm::cancelExport,
            onSaveAs = { file, format ->
                pendingSaveFile = file
                val safe = state.project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "kineticlab" }
                if (format == ExportFormat.WEBM) {
                    webmSaveLauncher.launch("$safe.webm")
                } else {
                    mp4SaveLauncher.launch("$safe.mp4")
                }
            },
            onShare = { file, format ->
                try {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val mime = if (format == ExportFormat.WEBM) "video/webm" else "video/mp4"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Video"))
                } catch (_: Exception) {
                    vm.showMessage("Could not open share sheet")
                }
            },
            onDismiss = {
                vm.resetExportState()
                showExportDialog = false
            }
        )
    }

    if (showSettingsDialog) {
        StudioSettingsDialog(
            projectTitle = state.project.title,
            autoKeyframe = state.autoKeyframe,
            showGuides = state.showGuides,
            onRenameProject = vm::renameProject,
            onToggleAutoKf = vm::toggleAutoKeyframe,
            onToggleGuides = vm::toggleGuides,
            onChangePin = vm::startChangePin,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showPromptDialog) {
        PromptToVideoDialog(
            currentPreset = state.project.canvasPreset,
            promptState = state.promptState,
            onGenerate = vm::generateVideoFromPrompt,
            onCancel = vm::cancelPromptGeneration,
            onReset = vm::resetPromptState,
            onDismiss = { showPromptDialog = false }
        )
    }
}

@Composable
private fun StudioTopBar(
    projectTitle: String,
    onProjects: () -> Unit,
    onPromptVideo: () -> Unit,
    onSettings: () -> Unit,
    onLock: () -> Unit,
    onExport: () -> Unit
) {
    Surface(
        color = ObsidianBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Project selector pill
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, StudioHairline, RoundedCornerShape(10.dp))
                    .clickable(onClick = onProjects)
                    .testTag("top_projects_btn"),
                color = StudioSurfaceElevated
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Folder, contentDescription = "Projects", tint = NeonGreen, modifier = Modifier.size(16.dp))
                    Text(
                        text = projectTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onPromptVideo, modifier = Modifier.testTag("top_prompt_btn")) {
                Icon(Icons.Default.AutoAwesome, contentDescription = "Prompt to video", tint = NeonGreen, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onSettings, modifier = Modifier.testTag("top_settings_btn")) {
                Icon(Icons.Default.Settings, contentDescription = "Studio settings", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onLock, modifier = Modifier.testTag("top_lock_btn")) {
                Icon(Icons.Default.Lock, contentDescription = "Lock studio", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }

            // Primary Export .webm CTA
            Surface(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onExport)
                    .testTag("top_export_btn"),
                color = NeonGreen
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.VideoFile, contentDescription = "Export video", tint = OnNeonDark, modifier = Modifier.size(16.dp))
                    Text("EXPORT", style = MaterialTheme.typography.labelSmall, color = OnNeonDark)
                }
            }
        }
    }
}

@Composable
private fun TransportStrip(state: StudioUiState, vm: StudioViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::undo, enabled = state.canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (state.canUndo) TextPrimary else TextMuted, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = vm::redo, enabled = state.canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (state.canRedo) TextPrimary else TextMuted, modifier = Modifier.size(19.dp))
            }
        }

        // Playhead & Play/Pause center cluster
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = { vm.jumpKeyframe(forward = false) }) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous keyframe", tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = vm::togglePlay)
                    .testTag("transport_play_btn"),
                color = NeonGreen
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = OnNeonDark,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            IconButton(onClick = { vm.jumpKeyframe(forward = true) }) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next keyframe", tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
        }

        // Timecode + Quick Keyframe button
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = AnimationMath.formatTimecode(state.currentTimeSec),
                style = MaterialTheme.typography.labelMedium,
                color = NeonGreen
            )
            IconButton(
                onClick = { vm.addOrUpdateKeyframeAtPlayhead() },
                enabled = state.activeLayer != null,
                modifier = Modifier.testTag("transport_add_kf_btn")
            ) {
                Icon(
                    Icons.Default.Diamond,
                    contentDescription = "Add keyframe",
                    tint = if (state.activeLayer != null) KeyframeAmber else TextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun InspectorBody(
    state: StudioUiState,
    vm: StudioViewModel,
    onPickImage: () -> Unit,
    onPickAudio: () -> Unit,
    onPromptVideo: () -> Unit
) {
    val activeScene = state.activeScene ?: return
    val idx = state.project.scenes.indexOfFirst { it.id == activeScene.id }

    when (state.activeTab) {
        InspectorTab.ADD -> AddInspectorPanel(
            isDoodleMode = state.isDoodleMode,
            brushColorHex = state.brushColorHex,
            brushWidthRatio = state.brushWidthRatio,
            onAddCharacter = vm::addCharacter,
            onAddShape = vm::addShape,
            onAddCaption = { style -> vm.addCaption(style = style) },
            onPickImage = onPickImage,
            onToggleDoodle = vm::setDoodleMode,
            onBrushChange = vm::setBrush,
            onPromptVideo = onPromptVideo
        )
        InspectorTab.SCENE -> SceneInspectorPanel(
            scene = activeScene,
            canMoveLeft = idx > 0,
            canMoveRight = idx in 0 until state.project.scenes.lastIndex,
            canDelete = state.project.scenes.size > 1,
            onDurationChange = vm::updateActiveSceneDuration,
            onBgChange = { s, e -> vm.updateActiveScene { it.copy(bgColorHex = s, bgGradientEndHex = e) } },
            onToggleGrid = { vm.updateActiveScene { it.copy(showGrid = !it.showGrid) } },
            onTransitionChange = { t -> vm.updateActiveScene { it.copy(transitionIn = t) } },
            onDuplicate = vm::duplicateActiveScene,
            onDelete = vm::deleteActiveScene,
            onMove = vm::moveActiveScene,
            onRename = { n -> vm.updateActiveScene { it.copy(name = n) } }
        )
        InspectorTab.LAYER -> LayerInspectorPanel(
            scene = activeScene,
            selectedLayer = state.activeLayer,
            localTimeSec = state.localTimeSec,
            onSelectLayer = { id -> vm.selectLayer(id) },
            onUpdateLayer = { fn -> vm.updateActiveLayer(fn) },
            onUpdatePose = vm::updateLayerPoseProperty,
            onAddKeyframe = { vm.addOrUpdateKeyframeAtPlayhead() },
            onDeleteKeyframe = vm::deleteKeyframe,
            onReorderLayer = vm::reorderActiveLayer,
            onDuplicateLayer = vm::duplicateActiveLayer,
            onDeleteLayer = vm::deleteActiveLayer
        )
        InspectorTab.CAMERA -> CameraInspectorPanel(
            camera = activeScene.camera,
            onUpdateCamera = vm::updateActiveCamera
        )
        InspectorTab.AUDIO -> AudioInspectorPanel(
            audio = state.project.audioTrack,
            onPickAudio = onPickAudio,
            onUpdateAudio = vm::updateAudioTrack,
            onRemoveAudio = vm::removeAudioTrack
        )
    }
}

@Composable
private fun InspectorTabBar(
    activeTab: InspectorTab,
    onSelectTab: (InspectorTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(ObsidianBg)
            .border(width = 0.8.dp, color = StudioHairline.copy(alpha = 0.7f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        val tabs: List<Pair<InspectorTab, ImageVector>> = listOf(
            InspectorTab.SCENE to Icons.Default.Movie,
            InspectorTab.ADD to Icons.Default.AddBox,
            InspectorTab.LAYER to Icons.Default.Layers,
            InspectorTab.CAMERA to Icons.Default.Videocam,
            InspectorTab.AUDIO to Icons.Default.MusicNote
        )
        tabs.forEach { (tab, icon) ->
            val selected = activeTab == tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onSelectTab(tab) }
                    .testTag("tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (selected) NeonGreen else TextMuted,
                    modifier = Modifier.size(19.dp)
                )
                AnimatedVisibility(visible = true) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) NeonGreen else TextMuted
                    )
                }
            }
        }
    }
}
