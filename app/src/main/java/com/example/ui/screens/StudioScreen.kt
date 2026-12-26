package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CartoonProject
import com.example.data.StoryboardScene
import com.example.data.WildToonCatalog
import com.example.media.MediaCacheAndImport
import com.example.ui.components.SampleArtworkImage
import com.example.ui.components.ScrollableOptionChips
import kotlinx.coroutines.delay

@Composable
fun StudioScreen(
    project: CartoonProject,
    selectedSceneIndex: Int,
    busySceneIndex: Int?,
    mediaCacheRevision: Int,
    isSpeaking: Boolean,
    musicEnabled: Boolean,
    loadSceneBitmap: (String) -> Bitmap?,
    onSelectScene: (Int) -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onSpeakDialogue: (dialogue: String, speaker: String) -> Unit,
    onStopSpeech: () -> Unit,
    onSaveProject: () -> Unit,
    onUpdateScene: (Int, StoryboardScene) -> Unit,
    onMoveScene: (Int, Int) -> Unit,
    onDeleteScene: (Int) -> Unit,
    onAddScene: () -> Unit,
    onRegenerateScene: (Int, String) -> Unit,
    onGenerateSceneArtwork: (Int) -> Unit,
    onRecordExport: (formatLabel: String, exportType: String) -> Unit,
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var editingSceneIndex by remember { mutableStateOf<Int?>(null) }

    val scenes = project.scenes
    val safeIndex = selectedSceneIndex.coerceIn(0, (scenes.size - 1).coerceAtLeast(0))
    val activeScene = scenes.getOrNull(safeIndex)

    // Auto-advance storyboard playback with real TTS voiceover
    LaunchedEffect(isPlaying, safeIndex, scenes.size) {
        if (isPlaying && activeScene != null) {
            if (activeScene.dialogue.isNotBlank()) {
                onSpeakDialogue(activeScene.dialogue, activeScene.speaker)
            }
            delay((activeScene.durationSec.coerceIn(4, 15) * 1000L))
            if (safeIndex < scenes.lastIndex) {
                onSelectScene(safeIndex + 1)
            } else {
                isPlaying = false
                onStopSpeech()
            }
        }
    }

    val stageBitmap = remember(activeScene?.imageKey, mediaCacheRevision) {
        activeScene?.imageKey?.takeIf { it.isNotBlank() }?.let { loadSceneBitmap(it) }
    }

    val aspectFloat = when (project.aspectRatio) {
        "9:16" -> 0.72f
        "1:1" -> 1f
        else -> 16f / 9f
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(project.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                        Text(
                            "${project.style} • ${project.aspectRatio} • ${project.resolution} • ${project.language}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onSaveProject,
                        modifier = Modifier.testTag("studio_save_cloud_button"),
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }

            // Animated Preview Stage
            if (activeScene != null) {
                item {
                    AnimatedPreviewStage(
                        project = project,
                        scene = activeScene,
                        bitmap = stageBitmap,
                        aspectFloat = aspectFloat,
                        isPlaying = isPlaying,
                        isSpeaking = isSpeaking,
                    )
                }

                // Transport Bar
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(22.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(
                                progress = {
                                    if (scenes.isEmpty()) 0f else (safeIndex + 1f) / scenes.size.toFloat()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                IconButton(
                                    onClick = { onSelectScene((safeIndex - 1).coerceAtLeast(0)) },
                                    enabled = safeIndex > 0,
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_prev_scene))
                                }
                                Button(
                                    onClick = {
                                        if (isPlaying) {
                                            isPlaying = false
                                            onStopSpeech()
                                        } else {
                                            isPlaying = true
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("studio_play_pause_button"),
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_play_pause),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPlaying) "Pause" else "Play Preview")
                                }
                                IconButton(
                                    onClick = { onSelectScene((safeIndex + 1).coerceAtMost(scenes.lastIndex)) },
                                    enabled = safeIndex < scenes.lastIndex,
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_scene))
                                }
                                IconButton(onClick = onToggleMusic) {
                                    Icon(
                                        if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                        contentDescription = "Toggle studio synth music",
                                        tint = if (musicEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = onToggleSubtitles) {
                                    Icon(
                                        Icons.Rounded.Subtitles,
                                        contentDescription = "Toggle subtitles",
                                        tint = if (project.subtitlesEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = "Scene ${safeIndex + 1}/${scenes.size} • Voice: ${project.language} TTS • Synth Score: ${if (musicEnabled) project.musicMood else "Muted"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Export & Honest Video Pipeline Status Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Export Storyboard & Package", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Preview plays live animated scenes + voiceovers right here. MP4 cloud stitching requires a server-side video backend (FFmpeg / video API), so you can export the full production package below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val json = MediaCacheAndImport.buildStoryboardJson(project)
                                    onRecordExport("Storyboard JSON", "STORYBOARD_JSON")
                                    MediaCacheAndImport.shareText(context, "${project.title} Storyboard", json)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_button"),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("JSON")
                            }
                            Button(
                                onClick = {
                                    val txt = MediaCacheAndImport.buildScriptText(project)
                                    onRecordExport("Script Package TXT", "SCRIPT_TXT")
                                    MediaCacheAndImport.shareText(context, "${project.title} Script", txt)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_script_button"),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Script")
                            }
                        }
                    }
                }
            }

            // Storyboard Scenes Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Storyboard Scenes (${scenes.size})", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onAddScene,
                        modifier = Modifier.testTag("studio_add_scene_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            // Scene Cards
            itemsIndexed(scenes, key = { idx, s -> "${s.sceneNumber}_${idx}_${s.title}" }) { idx, scene ->
                val isSelected = idx == safeIndex
                val isBusy = busySceneIndex == idx
                SceneEditorCard(
                    scene = scene,
                    isSelected = isSelected,
                    isBusy = isBusy,
                    canMoveUp = idx > 0,
                    canMoveDown = idx < scenes.lastIndex,
                    canDelete = scenes.size > 1,
                    onSelect = { onSelectScene(idx) },
                    onSpeak = { onSpeakDialogue(scene.dialogue, scene.speaker) },
                    onGenerateArt = { onGenerateSceneArtwork(idx) },
                    onRegenerate = { onRegenerateScene(idx, "") },
                    onEdit = { editingSceneIndex = idx },
                    onMoveUp = { onMoveScene(idx, -1) },
                    onMoveDown = { onMoveScene(idx, 1) },
                    onDelete = { onDeleteScene(idx) },
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    editingSceneIndex?.let { idx ->
        val scene = scenes.getOrNull(idx)
        if (scene != null) {
            EditSceneDialog(
                scene = scene,
                onDismiss = { editingSceneIndex = null },
                onSave = { updated ->
                    onUpdateScene(idx, updated)
                    editingSceneIndex = null
                },
            )
        }
    }
}

@Composable
private fun AnimatedPreviewStage(
    project: CartoonProject,
    scene: StoryboardScene,
    bitmap: Bitmap?,
    aspectFloat: Float,
    isPlaying: Boolean,
    isSpeaking: Boolean,
) {
    val bgPreset = remember(scene.background) { WildToonCatalog.findBackground(scene.background) }
    val speakerPreset = remember(scene.speaker) { WildToonCatalog.findAnimal(scene.speaker.ifBlank { "Fox" }) }
    val infinite = rememberInfiniteTransition(label = "StageAnim")
    val kenBurns by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isPlaying) 1.08f else 1.01f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "KenBurns",
    )
    val particleShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "Weather",
    )
    val lipPulse by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(260, easing = LinearEasing), RepeatMode.Reverse),
        label = "LipSync",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectFloat.coerceIn(0.72f, 1.85f))
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(bgPreset.topColor, bgPreset.bottomColor))),
    ) {
        // Artwork Layer
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = scene.title,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = kenBurns, scaleY = kenBurns),
                contentScale = ContentScale.Crop,
            )
        } else if (!project.sampleArtworkKey.isNullOrBlank()) {
            SampleArtworkImage(
                artworkKey = project.sampleArtworkKey,
                contentDescription = scene.title,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = kenBurns, scaleY = kenBurns),
            )
        }

        // Lighting overlay for time of day
        val lightingTint = when (scene.timeOfDay) {
            "Night" -> Color(0xFF0A142C).copy(alpha = 0.42f)
            "Sunset" -> Color(0xFFD9642B).copy(alpha = 0.22f)
            "Sunrise" -> Color(0xFFF7C96B).copy(alpha = 0.16f)
            else -> Color.Transparent
        }
        Box(modifier = Modifier.fillMaxSize().background(lightingTint))

        // Weather particle layer
        if (scene.weather in listOf("Rainy", "Snowy", "Magical Glow")) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = 24
                for (i in 0 until count) {
                    val x = ((i * 83f) % size.width)
                    val y = (((i * 59f) + particleShift * size.height) % size.height)
                    when (scene.weather) {
                        "Rainy" -> drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(x, y),
                            end = Offset(x - 6f, y + 18f),
                            strokeWidth = 2f,
                        )
                        "Snowy" -> drawCircle(
                            color = Color.White.copy(alpha = 0.72f),
                            radius = 4f,
                            center = Offset(x, y),
                        )
                        else -> drawCircle(
                            color = Color(0xFFFFE57F).copy(alpha = 0.55f),
                            radius = 5f,
                            center = Offset(x, size.height - y),
                        )
                    }
                }
            }
        }

        // Top badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(color = Color.Black.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                Text(
                    "Scene ${scene.sceneNumber} • ${scene.cameraAngle}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Surface(color = Color.Black.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                Text(
                    "${scene.timeOfDay} • ${scene.weather}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Speaking Character Pill + Lip-Sync Meter + Subtitles
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (scene.speaker.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(speakerPreset.emoji, fontSize = 14.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${scene.speaker} (${scene.expression})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary,
                            )
                            if (isSpeaking || isPlaying) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = lipPulse))
                                )
                            }
                        }
                    }
                }
            }
            if (project.subtitlesEnabled && scene.dialogue.isNotBlank()) {
                Text(
                    text = "\"${scene.dialogue}\"",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                )
            }
        }
    }
}

@Composable
private fun SceneEditorCard(
    scene: StoryboardScene,
    isSelected: Boolean,
    isBusy: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onSpeak: () -> Unit,
    onGenerateArt: () -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(22.dp),
            )
            .clickable { onSelect() },
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape, modifier = Modifier.size(32.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${scene.sceneNumber}", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(scene.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${scene.background} • ${scene.cameraAngle} • ${scene.durationSec}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }

            if (scene.action.isNotBlank()) {
                Text("Action: ${scene.action}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (scene.dialogue.isNotBlank()) {
                Text(
                    "${scene.speaker}: \"${scene.dialogue}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                "Expression: ${scene.expression} • SFX: ${scene.soundEffect}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row {
                    IconButton(onClick = onSpeak) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = stringResource(R.string.cd_speak_dialogue), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onGenerateArt, enabled = !isBusy) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = stringResource(R.string.cd_generate_image), tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = onRegenerate, enabled = !isBusy) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_regenerate_scene))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit))
                    }
                }
                Row {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.cd_move_up))
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.cd_move_down))
                    }
                    IconButton(onClick = onDelete, enabled = canDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.cd_delete_scene), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditSceneDialog(
    scene: StoryboardScene,
    onDismiss: () -> Unit,
    onSave: (StoryboardScene) -> Unit,
) {
    var title by remember { mutableStateOf(scene.title) }
    var dialogue by remember { mutableStateOf(scene.dialogue) }
    var action by remember { mutableStateOf(scene.action) }
    var background by remember { mutableStateOf(scene.background) }
    var camera by remember { mutableStateOf(scene.cameraAngle) }
    var expression by remember { mutableStateOf(scene.expression) }
    var duration by remember { mutableStateOf(scene.durationSec.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Scene ${scene.sceneNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dialogue, onValueChange = { dialogue = it }, label = { Text("Dialogue") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = action, onValueChange = { action = it }, label = { Text("Action") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text("Duration (sec)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Background", style = MaterialTheme.typography.labelSmall)
                ScrollableOptionChips(WildToonCatalog.backgroundPresets.map { it.name }, background, { background = it })
                Text("Camera Angle", style = MaterialTheme.typography.labelSmall)
                ScrollableOptionChips(WildToonCatalog.cameraAngles, camera, { camera = it })
                Text("Expression", style = MaterialTheme.typography.labelSmall)
                ScrollableOptionChips(WildToonCatalog.facialExpressions, expression, { expression = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        scene.copy(
                            title = title.ifBlank { scene.title },
                            dialogue = dialogue,
                            action = action,
                            background = background,
                            cameraAngle = camera,
                            expression = expression,
                            durationSec = duration.toIntOrNull()?.coerceIn(4, 60) ?: scene.durationSec,
                        )
                    )
                }
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
