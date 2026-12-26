package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.AsyncUiState
import com.example.data.WildToonCatalog
import com.example.media.StudioAudioEngine
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.AboutWildToonDialog
import com.example.ui.components.DirectorChatSheet
import com.example.ui.components.StatusBanner
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.WildToonTheme
import com.example.viewmodel.WildToonViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class StudioDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    CREATE(R.string.nav_create, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_create"),
    LIBRARY(R.string.nav_library, Icons.Rounded.CollectionsBookmark, Icons.Outlined.CollectionsBookmark, "nav_library"),
    STUDIO(R.string.nav_studio, Icons.Rounded.Movie, Icons.Outlined.Movie, "nav_studio"),
    PROJECTS(R.string.nav_projects, Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy, "nav_projects"),
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory: Configure App Check with launch intent before setContent, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            WildToonTheme {
                AppNavigationRoot()
            }
        }
    }
}

@Composable
private fun AppNavigationRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            WildToonAppShell(user = user)
        }
    }
}

@Composable
private fun WildToonAppShell(user: FirebaseUser) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val viewModel: WildToonViewModel = viewModel(
        key = user.uid,
        factory = WildToonViewModel.provideFactory(app, user.uid),
    )
    val audioEngine = remember(context) { StudioAudioEngine(context) }
    DisposableEffect(audioEngine) {
        onDispose { audioEngine.release() }
    }

    LaunchedEffect(user.uid) {
        viewModel.syncUserProfile(
            displayName = user.displayName ?: "Creator",
            email = user.email,
            photoUrl = user.photoUrl?.toString(),
        )
    }

    var currentTab by remember { mutableStateOf(StudioDestination.HOME) }
    var libraryInitialTab by remember { mutableIntStateOf(0) }
    var showDirectorSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var musicEnabled by remember { mutableStateOf(false) }

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val charactersState by viewModel.charactersState.collectAsStateWithLifecycle()
    val backgroundsState by viewModel.backgroundsState.collectAsStateWithLifecycle()
    val exportsState by viewModel.exportsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val selectedSceneIndex by viewModel.selectedSceneIndex.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingStoryboard.collectAsStateWithLifecycle()
    val genStatus by viewModel.generationStatus.collectAsStateWithLifecycle()
    val genProgress by viewModel.generationProgress.collectAsStateWithLifecycle()
    val busySceneIndex by viewModel.busySceneIndex.collectAsStateWithLifecycle()
    val isGeneratingAsset by viewModel.isGeneratingAsset.collectAsStateWithLifecycle()
    val assetPreviewBitmap by viewModel.assetPreviewBitmap.collectAsStateWithLifecycle()
    val assetPreviewLabel by viewModel.assetPreviewLabel.collectAsStateWithLifecycle()
    val mediaCacheRevision by viewModel.mediaCacheRevision.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val directorMessages by viewModel.directorMessages.collectAsStateWithLifecycle()
    val isDirectorBusy by viewModel.isDirectorBusy.collectAsStateWithLifecycle()
    val createMode by viewModel.createMode.collectAsStateWithLifecycle()
    val isSpeaking by audioEngine.isSpeaking.collectAsStateWithLifecycle()

    val savedCharacters = (charactersState as? AsyncUiState.Success)?.data.orEmpty()
    val savedBackgrounds = (backgroundsState as? AsyncUiState.Success)?.data.orEmpty()
    val projectCount = (projectsState as? AsyncUiState.Success)?.data?.size ?: 0

    // Back handler returns secondary tabs to Home
    BackHandler(enabled = currentTab != StudioDestination.HOME) {
        currentTab = StudioDestination.HOME
    }

    LaunchedEffect(musicEnabled, activeProject.musicMood) {
        if (musicEnabled) {
            audioEngine.startAmbientMusic(activeProject.musicMood)
        } else {
            audioEngine.stopAmbientMusic()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        StudioDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        StudioDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    StatusBanner(
                        statusMessage = statusMessage,
                        errorMessage = errorMessage,
                        onDismiss = { viewModel.clearBanner() },
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            StudioDestination.HOME -> HomeScreen(
                                userName = user.displayName ?: "Creator",
                                projectCount = projectCount,
                                savedCharacterCount = savedCharacters.size,
                                savedBackgroundCount = savedBackgrounds.size,
                                onGenerateFromPrompt = {
                                    viewModel.setCreateMode("PROMPT")
                                    currentTab = StudioDestination.CREATE
                                },
                                onGenerateFromScript = {
                                    viewModel.setCreateMode("SCRIPT")
                                    currentTab = StudioDestination.CREATE
                                },
                                onOpenSampleProject = { sample ->
                                    viewModel.openProject(sample)
                                    currentTab = StudioDestination.STUDIO
                                },
                                onOpenLibraryCharacters = {
                                    libraryInitialTab = 0
                                    currentTab = StudioDestination.LIBRARY
                                },
                                onOpenLibraryBackgrounds = {
                                    libraryInitialTab = 1
                                    currentTab = StudioDestination.LIBRARY
                                },
                                onOpenDirectorChat = { showDirectorSheet = true },
                                onOpenAbout = { showAboutDialog = true },
                            )

                            StudioDestination.CREATE -> CreateScreen(
                                mode = createMode,
                                savedCharacters = savedCharacters,
                                isGenerating = isGenerating,
                                generationStatus = genStatus,
                                generationProgress = genProgress,
                                onModeChange = { viewModel.setCreateMode(it) },
                                onGeneratePrompt = { prompt, chars, style, bgName, bgCat, tod, wx, dur, ratio, res, lang, voice, music, sfx ->
                                    viewModel.generateFromPrompt(
                                        prompt = prompt,
                                        selectedCharacters = chars,
                                        style = style,
                                        backgroundName = bgName,
                                        backgroundCategory = bgCat,
                                        timeOfDay = tod,
                                        weather = wx,
                                        targetDurationSec = dur,
                                        aspectRatio = ratio,
                                        resolution = res,
                                        language = lang,
                                        voiceStyle = voice,
                                        musicMood = music,
                                        environmentSound = sfx,
                                        onComplete = { currentTab = StudioDestination.STUDIO },
                                    )
                                },
                                onGenerateScript = { script, roles, style, bgName, bgCat, tod, wx, ratio, res, lang, voice, music, sfx ->
                                    viewModel.generateFromScript(
                                        script = script,
                                        roleMap = roles,
                                        style = style,
                                        defaultBackground = bgName,
                                        backgroundCategory = bgCat,
                                        timeOfDay = tod,
                                        weather = wx,
                                        aspectRatio = ratio,
                                        resolution = res,
                                        language = lang,
                                        voiceStyle = voice,
                                        musicMood = music,
                                        environmentSound = sfx,
                                        onComplete = { currentTab = StudioDestination.STUDIO },
                                    )
                                },
                                onMessage = { viewModel.postMessage(it) },
                                onError = { viewModel.postError(it) },
                            )

                            StudioDestination.LIBRARY -> LibraryScreen(
                                initialTab = libraryInitialTab,
                                savedCharacters = savedCharacters,
                                savedBackgrounds = savedBackgrounds,
                                isGeneratingAsset = isGeneratingAsset,
                                assetPreviewBitmap = assetPreviewBitmap,
                                assetPreviewLabel = assetPreviewLabel,
                                onDismissAssetPreview = { viewModel.clearAssetPreview() },
                                onSaveCharacter = { viewModel.saveCharacter(it) },
                                onDeleteCharacter = { viewModel.deleteCharacter(it) },
                                onGenerateCharacterPortrait = { viewModel.generateCharacterPortrait(it) },
                                onPreviewVoice = { text, pitch ->
                                    audioEngine.speak(text, activeProject.language, pitch = pitch)
                                },
                                onSaveBackground = { viewModel.saveBackground(it) },
                                onDeleteBackground = { viewModel.deleteBackground(it) },
                                onGenerateBackgroundArt = { name, desc, tod, wx ->
                                    viewModel.generateBackgroundArtwork(name, desc, tod, wx)
                                },
                                onApplyBackgroundToStudio = { name, cat, tod, wx ->
                                    viewModel.updateActiveProjectSettings { proj ->
                                        val updatedScenes = proj.scenes.toMutableList()
                                        val idx = selectedSceneIndex.coerceIn(0, (updatedScenes.size - 1).coerceAtLeast(0))
                                        if (idx in updatedScenes.indices) {
                                            updatedScenes[idx] = updatedScenes[idx].copy(background = name, timeOfDay = tod, weather = wx)
                                        }
                                        proj.copy(backgroundName = name, backgroundCategory = cat, timeOfDay = tod, weather = wx, scenes = updatedScenes)
                                    }
                                    viewModel.postMessage("Applied $name ($tod, $wx) to Studio!")
                                    currentTab = StudioDestination.STUDIO
                                },
                                onPickCustomBackgroundPhoto = { uri ->
                                    viewModel.applyPickedBackgroundUri(uri)
                                    currentTab = StudioDestination.STUDIO
                                },
                            )

                            StudioDestination.STUDIO -> StudioScreen(
                                project = activeProject,
                                selectedSceneIndex = selectedSceneIndex,
                                busySceneIndex = busySceneIndex,
                                mediaCacheRevision = mediaCacheRevision,
                                isSpeaking = isSpeaking,
                                musicEnabled = musicEnabled,
                                loadSceneBitmap = { viewModel.loadSceneBitmap(it) },
                                onSelectScene = { viewModel.selectScene(it) },
                                onToggleMusic = { musicEnabled = !musicEnabled },
                                onToggleSubtitles = {
                                    viewModel.updateActiveProjectSettings { it.copy(subtitlesEnabled = !it.subtitlesEnabled) }
                                },
                                onSpeakDialogue = { dialogue, speaker ->
                                    val customPitch = savedCharacters.firstOrNull {
                                        it.name.equals(speaker, true) || it.species.equals(speaker, true)
                                    }?.voicePitch?.toFloat()
                                    val pitch = customPitch ?: WildToonCatalog.findAnimal(speaker).defaultPitch.toFloat()
                                    audioEngine.speak(dialogue, activeProject.language, pitch = pitch)
                                },
                                onStopSpeech = { audioEngine.stopSpeaking() },
                                onSaveProject = { viewModel.saveActiveProjectToCloud() },
                                onUpdateScene = { idx, scene -> viewModel.updateScene(idx, scene) },
                                onMoveScene = { idx, delta -> viewModel.moveScene(idx, delta) },
                                onDeleteScene = { viewModel.deleteScene(it) },
                                onAddScene = { viewModel.addBlankScene() },
                                onRegenerateScene = { idx, hint -> viewModel.regenerateScene(idx, hint) },
                                onGenerateSceneArtwork = { viewModel.generateSceneArtwork(it) },
                                onRecordExport = { label, type -> viewModel.recordExport(label, type) },
                            )

                            StudioDestination.PROJECTS -> ProjectsScreen(
                                projectsState = projectsState,
                                exportsState = exportsState,
                                savedCharacterCount = savedCharacters.size,
                                savedBackgroundCount = savedBackgrounds.size,
                                onCreateNew = { currentTab = StudioDestination.CREATE },
                                onOpenProject = { proj ->
                                    viewModel.openProject(proj)
                                    currentTab = StudioDestination.STUDIO
                                },
                                onDeleteProject = { viewModel.deleteProject(it) },
                                onOpenAboutAccount = { showAboutDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDirectorSheet) {
        DirectorChatSheet(
            messages = directorMessages,
            isBusy = isDirectorBusy,
            language = activeProject.language,
            onSendMessage = { msg ->
                viewModel.sendDirectorMessage(msg) { reply ->
                    audioEngine.speak(reply, activeProject.language, pitch = 1.05f)
                }
            },
            onSpeakText = { text -> audioEngine.speak(text, activeProject.language, pitch = 1.05f) },
            onDismiss = { showDirectorSheet = false },
        )
    }

    if (showAboutDialog) {
        AboutWildToonDialog(
            userName = user.displayName ?: "Creator",
            userEmail = user.email,
            onSignOut = {
                audioEngine.stopAmbientMusic()
                audioEngine.stopSpeaking()
                signOutUser(context, scope)
            },
            onDismiss = { showAboutDialog = false },
        )
    }
}
