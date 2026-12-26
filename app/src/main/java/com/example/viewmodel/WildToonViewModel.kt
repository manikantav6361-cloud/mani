package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.WildToonAiService
import com.example.data.AsyncUiState
import com.example.data.CartoonProject
import com.example.data.DirectorChatMessage
import com.example.data.ExportRecord
import com.example.data.SavedBackground
import com.example.data.SavedCharacter
import com.example.data.StoryboardScene
import com.example.data.WildToonCatalog
import com.example.data.WildToonRepository
import com.example.media.MediaCacheAndImport
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "WildToonVM"
private const val STOP_TIMEOUT_MS = 5000L

class WildToonViewModel(
    private val app: Application,
    private val repository: WildToonRepository,
    private val aiService: WildToonAiService,
    private val currentUserId: String,
) : ViewModel() {

    val projectsState: StateFlow<AsyncUiState<List<CartoonProject>>> =
        repository.observeProjects(currentUserId)
            .map<List<CartoonProject>, AsyncUiState<List<CartoonProject>>> { AsyncUiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing projects", fsErr ?: error)
                emit(AsyncUiState.Error((fsErr ?: error).message ?: "Unable to load projects."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AsyncUiState.Loading)

    val charactersState: StateFlow<AsyncUiState<List<SavedCharacter>>> =
        repository.observeCharacters(currentUserId)
            .map<List<SavedCharacter>, AsyncUiState<List<SavedCharacter>>> { AsyncUiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing characters", fsErr ?: error)
                emit(AsyncUiState.Error((fsErr ?: error).message ?: "Unable to load characters."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AsyncUiState.Loading)

    val backgroundsState: StateFlow<AsyncUiState<List<SavedBackground>>> =
        repository.observeBackgrounds(currentUserId)
            .map<List<SavedBackground>, AsyncUiState<List<SavedBackground>>> { AsyncUiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing backgrounds", fsErr ?: error)
                emit(AsyncUiState.Error((fsErr ?: error).message ?: "Unable to load backgrounds."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AsyncUiState.Loading)

    val exportsState: StateFlow<AsyncUiState<List<ExportRecord>>> =
        repository.observeExports(currentUserId)
            .map<List<ExportRecord>, AsyncUiState<List<ExportRecord>>> { AsyncUiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing exports", fsErr ?: error)
                emit(AsyncUiState.Error((fsErr ?: error).message ?: "Unable to load exports."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AsyncUiState.Loading)

    private val _activeProject = MutableStateFlow(WildToonCatalog.sampleProjects.first())
    val activeProject: StateFlow<CartoonProject> = _activeProject.asStateFlow()

    private val _selectedSceneIndex = MutableStateFlow(0)
    val selectedSceneIndex: StateFlow<Int> = _selectedSceneIndex.asStateFlow()

    private val _isGeneratingStoryboard = MutableStateFlow(false)
    val isGeneratingStoryboard: StateFlow<Boolean> = _isGeneratingStoryboard.asStateFlow()

    private val _generationStatus = MutableStateFlow("")
    val generationStatus: StateFlow<String> = _generationStatus.asStateFlow()

    private val _generationProgress = MutableStateFlow(0f)
    val generationProgress: StateFlow<Float> = _generationProgress.asStateFlow()

    private val _busySceneIndex = MutableStateFlow<Int?>(null)
    val busySceneIndex: StateFlow<Int?> = _busySceneIndex.asStateFlow()

    private val _isGeneratingAsset = MutableStateFlow(false)
    val isGeneratingAsset: StateFlow<Boolean> = _isGeneratingAsset.asStateFlow()

    private val _assetPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val assetPreviewBitmap: StateFlow<Bitmap?> = _assetPreviewBitmap.asStateFlow()

    private val _assetPreviewLabel = MutableStateFlow("")
    val assetPreviewLabel: StateFlow<String> = _assetPreviewLabel.asStateFlow()

    private val _mediaCacheRevision = MutableStateFlow(0)
    val mediaCacheRevision: StateFlow<Int> = _mediaCacheRevision.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _directorMessages = MutableStateFlow(
        listOf(
            DirectorChatMessage(
                id = "welcome",
                isUser = false,
                text = "Hi creator! I'm your WildToon Story Director. Tell me a fun animal adventure idea or ask for scene dialogue, lighting, or twist suggestions!"
            )
        )
    )
    val directorMessages: StateFlow<List<DirectorChatMessage>> = _directorMessages.asStateFlow()

    private val _isDirectorBusy = MutableStateFlow(false)
    val isDirectorBusy: StateFlow<Boolean> = _isDirectorBusy.asStateFlow()

    private val _characterRefBitmap = MutableStateFlow<Bitmap?>(null)
    private val _createMode = MutableStateFlow("PROMPT")
    val createMode: StateFlow<String> = _createMode.asStateFlow()

    fun setCreateMode(mode: String) {
        _createMode.value = mode
    }

    fun syncUserProfile(displayName: String, email: String?, photoUrl: String?) {
        viewModelScope.launch {
            repository.upsertUserProfile(
                displayName = displayName,
                email = email,
                photoUrl = photoUrl,
                preferredLanguage = _activeProject.value.language,
            )
        }
    }

    fun clearBanner() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun postError(msg: String) {
        _errorMessage.value = msg
    }

    fun openProject(project: CartoonProject) {
        _activeProject.value = project
        _selectedSceneIndex.value = 0
        _mediaCacheRevision.value += 1
    }

    fun selectScene(index: Int) {
        val count = _activeProject.value.scenes.size
        if (count > 0) {
            _selectedSceneIndex.value = index.coerceIn(0, count - 1)
        }
    }

    fun updateActiveProjectSettings(transform: (CartoonProject) -> CartoonProject) {
        _activeProject.value = transform(_activeProject.value)
    }

    fun generateFromPrompt(
        prompt: String,
        selectedCharacters: List<String>,
        style: String,
        backgroundName: String,
        backgroundCategory: String,
        timeOfDay: String,
        weather: String,
        targetDurationSec: Int,
        aspectRatio: String,
        resolution: String,
        language: String,
        voiceStyle: String,
        musicMood: String,
        environmentSound: String,
        onComplete: () -> Unit,
    ) {
        if (prompt.isBlank()) {
            _errorMessage.value = "Please describe the cartoon story you want to create."
            return
        }
        viewModelScope.launch {
            _isGeneratingStoryboard.value = true
            _errorMessage.value = null
            _generationProgress.value = 0.25f
            _generationStatus.value = "Writing story arc & consistent cast with Gemini..."

            val customChars = (charactersState.value as? AsyncUiState.Success)?.data.orEmpty()
                .filter { saved -> selectedCharacters.any { it.equals(saved.name, true) || it.equals(saved.species, true) } }

            val result = aiService.generateStoryboardFromPrompt(
                prompt = prompt,
                selectedCharacters = selectedCharacters,
                customCharacterNotes = customChars,
                style = style,
                backgroundName = backgroundName,
                backgroundCategory = backgroundCategory,
                timeOfDay = timeOfDay,
                weather = weather,
                targetDurationSec = targetDurationSec,
                aspectRatio = aspectRatio,
                resolution = resolution,
                language = language,
                voiceStyle = voiceStyle,
                musicMood = musicMood,
                environmentSound = environmentSound,
            )

            result.fold(
                onSuccess = { project ->
                    _generationProgress.value = 0.85f
                    _generationStatus.value = "Saving storyboard to your cloud studio..."
                    val saveRes = repository.saveProject(project)
                    val finalProject = saveRes.getOrNull()?.let { project.copy(id = it) } ?: project
                    _activeProject.value = finalProject
                    _selectedSceneIndex.value = 0
                    _generationProgress.value = 1f
                    _isGeneratingStoryboard.value = false
                    _statusMessage.value = "Storyboard ready with ${finalProject.scenes.size} scenes!"
                    if (saveRes.isFailure) {
                        _errorMessage.value = "Storyboard created locally, but cloud save failed: ${saveRes.exceptionOrNull()?.localizedMessage}"
                    }
                    onComplete()
                },
                onFailure = { err ->
                    _isGeneratingStoryboard.value = false
                    _generationProgress.value = 0f
                    _errorMessage.value = "AI storyboard failed: ${err.localizedMessage ?: "Please retry."}"
                }
            )
        }
    }

    fun generateFromScript(
        script: String,
        roleMap: Map<String, String>,
        style: String,
        defaultBackground: String,
        backgroundCategory: String,
        timeOfDay: String,
        weather: String,
        aspectRatio: String,
        resolution: String,
        language: String,
        voiceStyle: String,
        musicMood: String,
        environmentSound: String,
        onComplete: () -> Unit,
    ) {
        if (script.isBlank()) {
            _errorMessage.value = "Please paste a script or import a TXT / DOCX file first."
            return
        }
        viewModelScope.launch {
            _isGeneratingStoryboard.value = true
            _errorMessage.value = null
            _generationProgress.value = 0.3f
            _generationStatus.value = "Preserving your dialogue & splitting scenes..."

            val result = aiService.analyzeScriptToStoryboard(
                script = script,
                characterRoleMap = roleMap,
                style = style,
                defaultBackground = defaultBackground,
                backgroundCategory = backgroundCategory,
                timeOfDay = timeOfDay,
                weather = weather,
                aspectRatio = aspectRatio,
                resolution = resolution,
                language = language,
                voiceStyle = voiceStyle,
                musicMood = musicMood,
                environmentSound = environmentSound,
            )

            result.fold(
                onSuccess = { project ->
                    _generationProgress.value = 0.85f
                    _generationStatus.value = "Saving script storyboard..."
                    val saveRes = repository.saveProject(project)
                    val finalProject = saveRes.getOrNull()?.let { project.copy(id = it) } ?: project
                    _activeProject.value = finalProject
                    _selectedSceneIndex.value = 0
                    _generationProgress.value = 1f
                    _isGeneratingStoryboard.value = false
                    _statusMessage.value = "Script split into ${finalProject.scenes.size} editable scenes!"
                    if (saveRes.isFailure) {
                        _errorMessage.value = "Script analyzed, but cloud save failed: ${saveRes.exceptionOrNull()?.localizedMessage}"
                    }
                    onComplete()
                },
                onFailure = { err ->
                    _isGeneratingStoryboard.value = false
                    _generationProgress.value = 0f
                    _errorMessage.value = "Script breakdown failed: ${err.localizedMessage ?: "Please retry."}"
                }
            )
        }
    }

    fun saveActiveProjectToCloud() {
        viewModelScope.launch {
            val current = _activeProject.value
            val result = repository.saveProject(current)
            result.fold(
                onSuccess = { savedId ->
                    _activeProject.value = current.copy(id = savedId)
                    _statusMessage.value = "Saved \"${current.title}\" to Cloud Firestore."
                },
                onFailure = { err ->
                    _errorMessage.value = "Save failed: ${err.localizedMessage ?: "Please check connection."}"
                }
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId).fold(
                onSuccess = { _statusMessage.value = "Project deleted." },
                onFailure = { _errorMessage.value = it.localizedMessage ?: "Delete failed." }
            )
        }
    }

    fun updateScene(index: Int, updated: StoryboardScene) {
        val current = _activeProject.value
        val list = current.scenes.toMutableList()
        if (index in list.indices) {
            list[index] = updated.copy(sceneNumber = index + 1)
            _activeProject.value = current.copy(scenes = list)
        }
    }

    fun moveScene(index: Int, delta: Int) {
        val current = _activeProject.value
        val target = index + delta
        if (index !in current.scenes.indices || target !in current.scenes.indices) return
        val list = current.scenes.toMutableList()
        val item = list.removeAt(index)
        list.add(target, item)
        val renumbered = list.mapIndexed { idx, s -> s.copy(sceneNumber = idx + 1) }
        _activeProject.value = current.copy(scenes = renumbered)
        _selectedSceneIndex.value = target
    }

    fun deleteScene(index: Int) {
        val current = _activeProject.value
        if (current.scenes.size <= 1 || index !in current.scenes.indices) return
        val list = current.scenes.toMutableList()
        list.removeAt(index)
        val renumbered = list.mapIndexed { idx, s -> s.copy(sceneNumber = idx + 1) }
        _activeProject.value = current.copy(scenes = renumbered)
        _selectedSceneIndex.value = (_selectedSceneIndex.value).coerceIn(0, renumbered.lastIndex)
    }

    fun addBlankScene() {
        val current = _activeProject.value
        if (current.scenes.size >= 20) {
            _errorMessage.value = "Maximum of 20 scenes per project reached."
            return
        }
        val nextNum = current.scenes.size + 1
        val newScene = StoryboardScene(
            sceneNumber = nextNum,
            title = "New Scene $nextNum",
            characters = current.characterNames.take(2),
            background = current.backgroundName,
            action = "Characters wave cheerfully and step forward.",
            dialogue = "Ready for our next big surprise?",
            speaker = current.characterNames.firstOrNull() ?: "Fox",
            cameraAngle = "Wide Shot",
            expression = "Happy",
            soundEffect = "Soft chime",
            durationSec = 10,
            timeOfDay = current.timeOfDay,
            weather = current.weather,
        )
        _activeProject.value = current.copy(scenes = current.scenes + newScene)
        _selectedSceneIndex.value = current.scenes.size
        _statusMessage.value = "Added Scene $nextNum."
    }

    fun regenerateScene(index: Int, instruction: String = "") {
        val current = _activeProject.value
        if (index !in current.scenes.indices) return
        viewModelScope.launch {
            _busySceneIndex.value = index
            _errorMessage.value = null
            aiService.regenerateSingleScene(current, index, instruction).fold(
                onSuccess = { newScene ->
                    updateScene(index, newScene)
                    _statusMessage.value = "Scene ${index + 1} refreshed!"
                },
                onFailure = { err ->
                    _errorMessage.value = "Scene regeneration failed: ${err.localizedMessage ?: "Retry."}"
                }
            )
            _busySceneIndex.value = null
        }
    }

    fun generateSceneArtwork(index: Int) {
        val current = _activeProject.value
        if (index !in current.scenes.indices) return
        val scene = current.scenes[index]
        viewModelScope.launch {
            _busySceneIndex.value = index
            _errorMessage.value = null
            val prompt = """
                Original ${current.style} animated film frame. No text, no watermarks.
                Characters: ${scene.characters.joinToString(", ").ifBlank { "cute cartoon animals" }}.
                Environment: ${scene.background}, ${scene.timeOfDay} lighting, ${scene.weather} weather.
                Camera angle: ${scene.cameraAngle}.
                Action & pose: ${scene.action}. Facial expression: ${scene.expression}.
                Vibrant family-friendly storytelling quality.
            """.trimIndent()
            aiService.generateArtwork(
                promptText = prompt,
                aspectRatio = current.aspectRatio,
                referenceBitmap = _characterRefBitmap.value,
            ).fold(
                onSuccess = { bmp ->
                    val cacheKey = MediaCacheAndImport.saveBitmapToLocalCache(
                        app,
                        "scene_${current.id}_${scene.sceneNumber}_${System.currentTimeMillis()}",
                        bmp
                    )
                    updateScene(index, scene.copy(imageKey = cacheKey))
                    _mediaCacheRevision.value += 1
                    _statusMessage.value = "AI artwork generated for Scene ${scene.sceneNumber}!"
                },
                onFailure = { err ->
                    _errorMessage.value = "Artwork generation failed: ${err.localizedMessage ?: "Check Blaze plan or retry."}"
                }
            )
            _busySceneIndex.value = null
        }
    }

    fun generateCharacterPortrait(character: SavedCharacter) {
        viewModelScope.launch {
            _isGeneratingAsset.value = true
            _errorMessage.value = null
            val prompt = """
                Full-body cute original 3D cartoon character portrait of ${character.name}, a friendly ${character.species}.
                Primary coat color: ${character.colorHex}. Outfit: ${character.outfit}. Accessory: ${character.accessory}.
                Personality expression: ${character.personality}.
                Extra details: ${character.appearancePrompt}.
                Soft warm studio backdrop, charming animated movie look, no text.
            """.trimIndent()
            aiService.generateArtwork(promptText = prompt, aspectRatio = "1:1").fold(
                onSuccess = { bmp ->
                    _characterRefBitmap.value = bmp
                    _assetPreviewBitmap.value = bmp
                    _assetPreviewLabel.value = "${character.name} (${character.species}) — set as consistency reference"
                    _statusMessage.value = "Character portrait ready & locked for scene consistency!"
                },
                onFailure = { err ->
                    _errorMessage.value = "Character portrait failed: ${err.localizedMessage ?: "Retry later."}"
                }
            )
            _isGeneratingAsset.value = false
        }
    }

    fun generateBackgroundArtwork(name: String, description: String, timeOfDay: String, weather: String) {
        viewModelScope.launch {
            _isGeneratingAsset.value = true
            _errorMessage.value = null
            val prompt = """
                Original colorful 3D animated cartoon environment background with NO characters and NO text.
                Setting: $name. Details: $description.
                Time of day: $timeOfDay. Weather: $weather.
                Lush depth, inviting storybook atmosphere, crisp cinematic lighting.
            """.trimIndent()
            aiService.generateArtwork(promptText = prompt, aspectRatio = "16:9").fold(
                onSuccess = { bmp ->
                    val key = MediaCacheAndImport.saveBitmapToLocalCache(
                        app,
                        "bg_${System.currentTimeMillis()}",
                        bmp
                    )
                    _assetPreviewBitmap.value = bmp
                    _assetPreviewLabel.value = "$name ($timeOfDay, $weather)"
                    val current = _activeProject.value
                    val updatedScenes = current.scenes.toMutableList()
                    if (_selectedSceneIndex.value in updatedScenes.indices) {
                        val idx = _selectedSceneIndex.value
                        updatedScenes[idx] = updatedScenes[idx].copy(background = name, timeOfDay = timeOfDay, weather = weather, imageKey = key)
                    }
                    _activeProject.value = current.copy(backgroundName = name, timeOfDay = timeOfDay, weather = weather, scenes = updatedScenes)
                    _mediaCacheRevision.value += 1
                    _statusMessage.value = "Custom AI background applied to active scene!"
                },
                onFailure = { err ->
                    _errorMessage.value = "Background generation failed: ${err.localizedMessage ?: "Retry later."}"
                }
            )
            _isGeneratingAsset.value = false
        }
    }

    fun applyPickedBackgroundUri(uri: Uri) {
        val current = _activeProject.value
        val idx = _selectedSceneIndex.value
        val key = MediaCacheAndImport.copyUriImageToLocalCache(app, uri, "custom_bg_${System.currentTimeMillis()}")
        if (key != null) {
            if (idx in current.scenes.indices) {
                updateScene(idx, current.scenes[idx].copy(background = "Custom Photo", imageKey = key))
            }
            _activeProject.value = _activeProject.value.copy(backgroundCategory = "CUSTOM", backgroundName = "Custom Photo")
            _mediaCacheRevision.value += 1
            _statusMessage.value = "Custom background image loaded into Scene ${idx + 1}!"
        } else {
            _errorMessage.value = "Could not load the selected photo."
        }
    }

    fun clearAssetPreview() {
        _assetPreviewBitmap.value = null
        _assetPreviewLabel.value = ""
    }

    fun saveCharacter(character: SavedCharacter) {
        viewModelScope.launch {
            repository.saveCharacter(character).fold(
                onSuccess = { _statusMessage.value = "Saved character \"${character.name}\"!" },
                onFailure = { _errorMessage.value = it.localizedMessage ?: "Could not save character." }
            )
        }
    }

    fun deleteCharacter(id: String) {
        viewModelScope.launch {
            repository.deleteCharacter(id).fold(
                onSuccess = { _statusMessage.value = "Character removed." },
                onFailure = { _errorMessage.value = it.localizedMessage ?: "Could not remove character." }
            )
        }
    }

    fun saveBackground(bg: SavedBackground) {
        viewModelScope.launch {
            repository.saveBackground(bg).fold(
                onSuccess = { _statusMessage.value = "Saved background \"${bg.name}\"!" },
                onFailure = { _errorMessage.value = it.localizedMessage ?: "Could not save background." }
            )
        }
    }

    fun deleteBackground(id: String) {
        viewModelScope.launch {
            repository.deleteBackground(id).fold(
                onSuccess = { _statusMessage.value = "Background removed." },
                onFailure = { _errorMessage.value = it.localizedMessage ?: "Could not remove background." }
            )
        }
    }

    fun recordExport(formatLabel: String, exportType: String) {
        val project = _activeProject.value
        viewModelScope.launch {
            val totalSec = project.scenes.sumOf { it.durationSec }.coerceAtLeast(1)
            repository.recordExport(
                ExportRecord(
                    projectId = project.id.ifBlank { "local_sample" },
                    projectTitle = project.title,
                    formatLabel = formatLabel,
                    aspectRatio = project.aspectRatio,
                    resolution = project.resolution,
                    durationSec = totalSec,
                    sceneCount = project.scenes.size,
                    exportType = exportType,
                )
            ).fold(
                onSuccess = { _statusMessage.value = "Logged \"$formatLabel\" in Download History." },
                onFailure = { _errorMessage.value = it.localizedMessage ?: "Could not record export." }
            )
        }
    }

    fun sendDirectorMessage(userText: String, onReply: (String) -> Unit = {}) {
        val trimmed = userText.trim()
        if (trimmed.isBlank()) return
        val historyPairs = _directorMessages.value.drop(1).takeLast(12).map { it.isUser to it.text }
        _directorMessages.value = _directorMessages.value + DirectorChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed,
        )
        viewModelScope.launch {
            _isDirectorBusy.value = true
            aiService.chatWithDirector(historyPairs, trimmed).fold(
                onSuccess = { reply ->
                    _directorMessages.value = _directorMessages.value + DirectorChatMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply,
                    )
                    onReply(reply)
                },
                onFailure = { err ->
                    _directorMessages.value = _directorMessages.value + DirectorChatMessage(
                        id = "e_${System.currentTimeMillis()}",
                        isUser = false,
                        text = "I hit a snag: ${err.localizedMessage ?: "Please try again."}",
                    )
                }
            )
            _isDirectorBusy.value = false
        }
    }

    fun loadSceneBitmap(key: String): Bitmap? =
        MediaCacheAndImport.loadBitmapFromLocalCache(app, key)

    companion object {
        fun provideFactory(app: Application, currentUserId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    WildToonViewModel(
                        app = app,
                        repository = WildToonRepository(db),
                        aiService = WildToonAiService(),
                        currentUserId = currentUserId,
                    )
                }
            }
    }
}
