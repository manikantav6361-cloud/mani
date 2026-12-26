package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SavedBackground
import com.example.data.SavedCharacter
import com.example.data.WildToonCatalog
import com.example.ui.components.ScrollableOptionChips

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    initialTab: Int,
    savedCharacters: List<SavedCharacter>,
    savedBackgrounds: List<SavedBackground>,
    isGeneratingAsset: Boolean,
    assetPreviewBitmap: Bitmap?,
    assetPreviewLabel: String,
    onDismissAssetPreview: () -> Unit,
    onSaveCharacter: (SavedCharacter) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onGenerateCharacterPortrait: (SavedCharacter) -> Unit,
    onPreviewVoice: (text: String, pitch: Float) -> Unit,
    onSaveBackground: (SavedBackground) -> Unit,
    onDeleteBackground: (String) -> Unit,
    onGenerateBackgroundArt: (name: String, desc: String, timeOfDay: String, weather: String) -> Unit,
    onApplyBackgroundToStudio: (name: String, category: String, timeOfDay: String, weather: String) -> Unit,
    onPickCustomBackgroundPhoto: (android.net.Uri) -> Unit,
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showCustomCharDialog by remember { mutableStateOf(false) }
    var bgCategoryFilter by remember { mutableStateOf("NATURAL") }
    var bgTimeOfDay by remember { mutableStateOf("Day") }
    var bgWeather by remember { mutableStateOf("Sunny") }
    var customBgName by remember { mutableStateOf("") }
    var customBgDesc by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCustomBackgroundPhoto(uri)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Characters & Worlds", style = MaterialTheme.typography.headlineLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Rounded.Pets, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("library_characters_tab"),
                        ) { Text("Characters") }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Rounded.Landscape, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("library_backgrounds_tab"),
                        ) { Text("Backgrounds") }
                    }
                }
            }

            if (isGeneratingAsset || assetPreviewBitmap != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isGeneratingAsset) "Generating AI artwork (30–60s)..." else assetPreviewLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!isGeneratingAsset) {
                                    IconButton(onClick = onDismissAssetPreview) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                                    }
                                }
                            }
                            if (isGeneratingAsset) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (assetPreviewBitmap != null) {
                                Image(
                                    bitmap = assetPreviewBitmap.asImageBitmap(),
                                    contentDescription = assetPreviewLabel,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item {
                    Button(
                        onClick = { showCustomCharDialog = true },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("create_custom_character_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create Custom Animal Character")
                    }
                }

                if (savedCharacters.isNotEmpty()) {
                    item {
                        Text("My Saved Characters (${savedCharacters.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(savedCharacters, key = { it.id }) { ch ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val preset = WildToonCatalog.findAnimal(ch.species)
                                Surface(
                                    color = parseHexColor(ch.colorHex, MaterialTheme.colorScheme.primaryContainer),
                                    shape = CircleShape,
                                    modifier = Modifier.size(50.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(preset.emoji, fontSize = 24.sp)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ch.name} • ${ch.species}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${ch.outfit} • ${ch.accessory} • ${ch.voiceGender}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        ch.personality,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onPreviewVoice("Hello! I am ${ch.name} the ${ch.species}!", ch.voicePitch.toFloat())
                                    }
                                ) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = stringResource(R.string.cd_speak_dialogue))
                                }
                                IconButton(onClick = { onGenerateCharacterPortrait(ch) }) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Generate AI portrait for ${ch.name}", tint = MaterialTheme.colorScheme.secondary)
                                }
                                IconButton(onClick = { onDeleteCharacter(ch.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete ${ch.name}", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Animal Character Library (22 Species)", style = MaterialTheme.typography.titleMedium)
                }

                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WildToonCatalog.animalPresets.forEach { preset ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(18.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .width(164.dp)
                                    .clickable {
                                        onPreviewVoice(
                                            "Hi! I am a ${preset.species.lowercase()}, ${preset.defaultPersonality}.",
                                            preset.defaultPitch.toFloat()
                                        )
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = parseHexColor(preset.colorHex, MaterialTheme.colorScheme.primaryContainer).copy(alpha = 0.2f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(preset.emoji, fontSize = 20.sp)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(preset.species, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        Text(preset.tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // BACKGROUNDS TAB
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Custom Environment & AI Generator", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = customBgName,
                                onValueChange = { customBgName = it },
                                label = { Text("World name (e.g. Rainbow Treehouse)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = customBgDesc,
                                onValueChange = { customBgDesc = it },
                                label = { Text("Describe the environment") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Time of Day", style = MaterialTheme.typography.labelMedium)
                            ScrollableOptionChips(
                                options = WildToonCatalog.timesOfDay,
                                selected = bgTimeOfDay,
                                onSelected = { bgTimeOfDay = it },
                            )
                            Text("Weather", style = MaterialTheme.typography.labelMedium)
                            ScrollableOptionChips(
                                options = WildToonCatalog.weatherConditions,
                                selected = bgWeather,
                                onSelected = { bgWeather = it },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pick_bg_photo_button"),
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Upload")
                                }
                                Button(
                                    onClick = {
                                        val nm = customBgName.ifBlank { "Magic Meadow" }
                                        val desc = customBgDesc.ifBlank { "Colorful animated storybook world" }
                                        onGenerateBackgroundArt(nm, desc, bgTimeOfDay, bgWeather)
                                    },
                                    enabled = !isGeneratingAsset,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("generate_bg_ai_button"),
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI World")
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (customBgName.isNotBlank()) {
                                        onSaveBackground(
                                            SavedBackground(
                                                name = customBgName,
                                                category = "CUSTOM",
                                                description = customBgDesc.ifBlank { "Custom world" },
                                                timeOfDay = bgTimeOfDay,
                                                weather = bgWeather,
                                            )
                                        )
                                        customBgName = ""
                                        customBgDesc = ""
                                    }
                                },
                                enabled = customBgName.isNotBlank(),
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save to Cloud")
                            }
                        }
                    }
                }

                if (savedBackgrounds.isNotEmpty()) {
                    item { Text("My Saved Backgrounds", style = MaterialTheme.typography.titleMedium) }
                    items(savedBackgrounds, key = { it.id }) { bg ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(18.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onApplyBackgroundToStudio(bg.name, bg.category, bg.timeOfDay, bg.weather) },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bg.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${bg.timeOfDay} • ${bg.weather} • ${bg.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteBackground(bg.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete ${bg.name}", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                item {
                    ScrollableOptionChips(
                        options = listOf("NATURAL", "HUMAN", "FANTASY"),
                        selected = bgCategoryFilter,
                        onSelected = { bgCategoryFilter = it },
                    )
                }

                val presets = WildToonCatalog.backgroundPresets.filter { it.category == bgCategoryFilter }
                items(presets, key = { it.name }) { preset ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onApplyBackgroundToStudio(preset.name, preset.category, bgTimeOfDay, bgWeather)
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.horizontalGradient(listOf(preset.topColor, preset.bottomColor)))
                                .padding(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(preset.emoji, fontSize = 22.sp)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(preset.description, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                                    Text("Tap to apply ($bgTimeOfDay • $bgWeather)", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showCustomCharDialog) {
        CustomCharacterDialog(
            onDismiss = { showCustomCharDialog = false },
            onSave = { char ->
                onSaveCharacter(char)
                showCustomCharDialog = false
            },
        )
    }
}

@Composable
private fun CustomCharacterDialog(
    onDismiss: () -> Unit,
    onSave: (SavedCharacter) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var species by remember { mutableStateOf("Fox") }
    var colorHex by remember { mutableStateOf("#E86826") }
    var outfit by remember { mutableStateOf("Explorer vest") }
    var accessory by remember { mutableStateOf("Red scarf") }
    var personality by remember { mutableStateOf("Cheerful and brave") }
    var voiceGender by remember { mutableStateOf("MALE") }
    var pitch by remember { mutableFloatStateOf(1.1f) }
    val swatches = listOf("#E86826", "#107F55", "#3B6E9C", "#D95B8A", "#C97800", "#6F4A33")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Animal Character") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Character Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ScrollableOptionChips(
                    options = WildToonCatalog.animalPresets.map { it.species },
                    selected = species,
                    onSelected = { species = it },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    swatches.forEach { hex ->
                        val isPicked = colorHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, MaterialTheme.colorScheme.primary))
                                .border(
                                    width = if (isPicked) 3.dp else 1.dp,
                                    color = if (isPicked) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { colorHex = hex },
                        )
                    }
                }
                OutlinedTextField(value = outfit, onValueChange = { outfit = it }, label = { Text("Outfit") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accessory, onValueChange = { accessory = it }, label = { Text("Accessory") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = personality, onValueChange = { personality = it }, label = { Text("Personality") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ScrollableOptionChips(
                    options = listOf("MALE", "FEMALE", "ANIMAL"),
                    selected = voiceGender,
                    onSelected = { voiceGender = it },
                )
                Text("Voice Pitch: ${"%.2f".format(pitch)}x", style = MaterialTheme.typography.labelSmall)
                Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.65f..1.65f)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = name.trim().ifBlank { "$species Pal" }
                    onSave(
                        SavedCharacter(
                            name = safeName,
                            species = species,
                            colorHex = colorHex,
                            outfit = outfit,
                            accessory = accessory,
                            personality = personality,
                            voiceGender = voiceGender,
                            voiceStyle = "Friendly",
                            voicePitch = pitch.toDouble(),
                            appearancePrompt = "Consistent cartoon $species colored $colorHex wearing $outfit and $accessory",
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun parseHexColor(hex: String, fallback: Color): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
