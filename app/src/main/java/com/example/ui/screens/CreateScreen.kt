package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SavedCharacter
import com.example.data.WildToonCatalog
import com.example.media.MediaCacheAndImport
import com.example.ui.components.ScrollableOptionChips
import com.example.ui.components.WrappingOptionChips

private const val EXAMPLE_PROMPT =
    "A cute baby elephant and a clever monkey are playing together in a beautiful green forest. Suddenly, they find a mysterious treasure box near a river."

private const val EXAMPLE_SCRIPT =
    """SCENE 1 - SUNNY FOREST RIVER
ELEPHANT: Good morning, Monkey! Look at how sparkly the river is today!
MONKEY: Let's race to the waterfall! Wait—what is that glowing wooden box under the fern?
PARROT: Squawk! That is the Lantern Chest of Kindness!"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateScreen(
    mode: String,
    savedCharacters: List<SavedCharacter>,
    isGenerating: Boolean,
    generationStatus: String,
    generationProgress: Float,
    onModeChange: (String) -> Unit,
    onGeneratePrompt: (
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
    ) -> Unit,
    onGenerateScript: (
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
    ) -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    var promptText by remember { mutableStateOf(EXAMPLE_PROMPT) }
    var scriptText by remember { mutableStateOf(EXAMPLE_SCRIPT) }
    var selectedAnimals by remember { mutableStateOf(setOf("Elephant", "Monkey")) }
    var selectedStyle by remember { mutableStateOf(WildToonCatalog.animationStyles.first()) }
    var bgCategory by remember { mutableStateOf("NATURAL") }
    var selectedBg by remember { mutableStateOf("Green Forest") }
    var timeOfDay by remember { mutableStateOf("Day") }
    var weather by remember { mutableStateOf("Sunny") }
    var durationSec by remember { mutableIntStateOf(60) }
    var aspectRatio by remember { mutableStateOf("16:9") }
    var resolution by remember { mutableStateOf("HD") }
    var language by remember { mutableStateOf("English") }
    var voiceStyle by remember { mutableStateOf("Playful Storyteller") }
    var musicMood by remember { mutableStateOf("Sunny Adventure") }
    var envSound by remember { mutableStateOf("Birds & River") }
    val roleAssignments = remember { mutableStateMapOf<String, String>() }

    // Detect speaking character names from SCRIPT lines (e.g. "ELEPHANT: hello")
    val detectedScriptRoles by remember(scriptText) {
        derivedStateOf {
            Regex("^([A-Z][A-Z0-9_ ]{1,18}):", RegexOption.MULTILINE)
                .findAll(scriptText)
                .map { it.groupValues[1].trim() }
                .distinct()
                .take(8)
                .toList()
        }
    }

    val scriptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            MediaCacheAndImport.readScriptFromUri(context, uri).fold(
                onSuccess = { text ->
                    scriptText = text
                    onMessage("Imported script (${text.length} characters).")
                },
                onFailure = { err ->
                    onError(err.localizedMessage ?: "Failed to read script file.")
                }
            )
        }
    }

    val filteredBgs = remember(bgCategory) {
        WildToonCatalog.backgroundPresets.filter { it.category == bgCategory }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create Cartoon Video", style = MaterialTheme.typography.headlineLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == "PROMPT",
                            onClick = { onModeChange("PROMPT") },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("mode_prompt_tab"),
                        ) {
                            Text("From Prompt")
                        }
                        SegmentedButton(
                            selected = mode == "SCRIPT",
                            onClick = { onModeChange("SCRIPT") },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("mode_script_tab"),
                        ) {
                            Text("From Script")
                        }
                    }
                }
            }

            if (isGenerating) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    generationStatus.ifBlank { "Generating cartoon storyboard..." },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { generationProgress.coerceIn(0.1f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "Powered by Gemini via Firebase AI Logic • Keeping characters consistent across scenes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            // Mode A or Mode B Input Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (mode == "PROMPT") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Describe Your Cartoon", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = { promptText = EXAMPLE_PROMPT }) {
                                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Example")
                                }
                            }
                            OutlinedTextField(
                                value = promptText,
                                onValueChange = { promptText = it },
                                minLines = 4,
                                maxLines = 7,
                                label = { Text("Video story description") },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("prompt_input_field"),
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Paste or Import Script", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = {
                                        scriptPicker.launch(
                                            arrayOf(
                                                "text/plain",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("import_script_button"),
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("TXT / DOCX")
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Original script & dialogue preserved verbatim. Edit scenes freely before previewing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = scriptText,
                                onValueChange = { scriptText = it },
                                minLines = 6,
                                maxLines = 12,
                                label = { Text("Full story or dialogue script") },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("script_input_field"),
                            )

                            if (detectedScriptRoles.isNotEmpty()) {
                                Text("Assign Animals to Detected Roles", style = MaterialTheme.typography.titleSmall)
                                detectedScriptRoles.forEach { role ->
                                    val assigned = roleAssignments[role]
                                        ?: WildToonCatalog.animalPresets.firstOrNull { it.species.equals(role, ignoreCase = true) }?.species
                                        ?: "Fox"
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("$role -> $assigned", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        ScrollableOptionChips(
                                            options = WildToonCatalog.animalPresets.map { it.species },
                                            selected = assigned,
                                            onSelected = { roleAssignments[role] = it },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Animal Character Selection (Prompt Mode)
            if (mode == "PROMPT") {
                item {
                    SectionCard("Animal Characters (${selectedAnimals.size} selected)") {
                        if (savedCharacters.isNotEmpty()) {
                            Text("Your Saved Custom Cast", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                savedCharacters.forEach { saved ->
                                    val label = saved.name
                                    FilterChip(
                                        selected = label in selectedAnimals,
                                        onClick = {
                                            selectedAnimals = if (label in selectedAnimals) selectedAnimals - label else selectedAnimals + label
                                        },
                                        label = { Text("${saved.name} (${saved.species})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                        ),
                                    )
                                }
                            }
                        }
                        Text("WildToon Animal Library (22 species)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        WrappingOptionChips(
                            options = WildToonCatalog.animalPresets.map { "${it.emoji} ${it.species}" },
                            selectedSet = selectedAnimals.map { name ->
                                val preset = WildToonCatalog.findAnimal(name)
                                "${preset.emoji} ${preset.species}"
                            }.toSet(),
                            onToggle = { display ->
                                val species = display.substringAfter(' ')
                                selectedAnimals = if (species in selectedAnimals) {
                                    (selectedAnimals - species).ifEmpty { setOf(species) }
                                } else {
                                    (selectedAnimals + species).take(10).toSet()
                                }
                            },
                        )
                    }
                }
            }

            // Animation Style & Environment Settings
            item {
                SectionCard("Animation Style & World") {
                    Text("Animation Style", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.animationStyles,
                        selected = selectedStyle,
                        onSelected = { selectedStyle = it },
                    )

                    Text("Environment Category", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = listOf("NATURAL", "HUMAN", "FANTASY"),
                        selected = bgCategory,
                        onSelected = {
                            bgCategory = it
                            selectedBg = WildToonCatalog.backgroundPresets.firstOrNull { bg -> bg.category == it }?.name ?: "Green Forest"
                        },
                    )

                    Text("Background Location", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = filteredBgs.map { it.name },
                        selected = selectedBg,
                        onSelected = { selectedBg = it },
                    )

                    Text("Time of Day", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.timesOfDay,
                        selected = timeOfDay,
                        onSelected = { timeOfDay = it },
                    )

                    Text("Weather & Atmosphere", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.weatherConditions,
                        selected = weather,
                        onSelected = { weather = it },
                    )
                }
            }

            // Video, Language & Audio Settings
            item {
                SectionCard("Video Format, Language & Audio") {
                    if (mode == "PROMPT") {
                        Text("Target Duration: ${durationSec}s", style = MaterialTheme.typography.titleSmall)
                        ScrollableOptionChips(
                            options = WildToonCatalog.durationOptions.map { it.second },
                            selected = WildToonCatalog.durationOptions.firstOrNull { it.first == durationSec }?.second ?: "1 min",
                            onSelected = { label ->
                                durationSec = WildToonCatalog.durationOptions.firstOrNull { it.second == label }?.first ?: 60
                            },
                        )
                        Slider(
                            value = durationSec.toFloat(),
                            onValueChange = { durationSec = it.toInt() },
                            valueRange = 15f..300f,
                        )
                    }

                    Text("Aspect Ratio (YouTube / Reels / Social)", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.aspectRatios,
                        selected = aspectRatio,
                        onSelected = { aspectRatio = it },
                    )

                    Text("Output Resolution", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.resolutions,
                        selected = resolution,
                        onSelected = { resolution = it },
                    )

                    Text("Language (Voice & Subtitles)", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.languages,
                        selected = language,
                        onSelected = { language = it },
                    )

                    Text("Character Voice Style", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.voiceStyles,
                        selected = voiceStyle,
                        onSelected = { voiceStyle = it },
                    )

                    Text("Background Music Mood", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.musicMoods,
                        selected = musicMood,
                        onSelected = { musicMood = it },
                    )

                    Text("Ambient Environment Sound", style = MaterialTheme.typography.titleSmall)
                    ScrollableOptionChips(
                        options = WildToonCatalog.environmentSounds,
                        selected = envSound,
                        onSelected = { envSound = it },
                    )
                }
            }

            // Primary Generate Action
            item {
                Button(
                    onClick = {
                        if (mode == "PROMPT") {
                            onGeneratePrompt(
                                promptText,
                                selectedAnimals.toList(),
                                selectedStyle,
                                selectedBg,
                                bgCategory,
                                timeOfDay,
                                weather,
                                durationSec,
                                aspectRatio,
                                resolution,
                                language,
                                voiceStyle,
                                musicMood,
                                envSound,
                            )
                        } else {
                            val finalRoles = detectedScriptRoles.associateWith { role ->
                                roleAssignments[role]
                                    ?: WildToonCatalog.animalPresets.firstOrNull { it.species.equals(role, true) }?.species
                                    ?: "Fox"
                            }
                            onGenerateScript(
                                scriptText,
                                finalRoles,
                                selectedStyle,
                                selectedBg,
                                bgCategory,
                                timeOfDay,
                                weather,
                                aspectRatio,
                                resolution,
                                language,
                                voiceStyle,
                                musicMood,
                                envSound,
                            )
                        }
                    },
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("generate_storyboard_button"),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Creating Storyboard...")
                    } else {
                        Icon(
                            if (mode == "PROMPT") Icons.Rounded.AutoAwesome else Icons.Rounded.Description,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (mode == "PROMPT") "Generate Cartoon Storyboard" else "Analyze Script & Build Scenes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
