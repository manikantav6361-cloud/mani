package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Creator",
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredLanguage: String = "English",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoryboardScene(
    val sceneNumber: Int = 1,
    val title: String = "Opening Scene",
    val characters: List<String> = emptyList(),
    val background: String = "Green Forest",
    val action: String = "",
    val dialogue: String = "",
    val speaker: String = "",
    val cameraAngle: String = "Wide Shot",
    val expression: String = "Happy",
    val soundEffect: String = "Forest breeze",
    val durationSec: Int = 10,
    val timeOfDay: String = "Day",
    val weather: String = "Sunny",
    val imageKey: String = "",
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "sceneNumber" to sceneNumber,
        "title" to title.take(100),
        "characters" to characters.take(10),
        "background" to background.take(80),
        "action" to action.take(400),
        "dialogue" to dialogue.take(600),
        "speaker" to speaker.take(60),
        "cameraAngle" to cameraAngle.take(40),
        "expression" to expression.take(40),
        "soundEffect" to soundEffect.take(60),
        "durationSec" to durationSec.coerceIn(3, 120),
        "timeOfDay" to timeOfDay.take(40),
        "weather" to weather.take(40),
        "imageKey" to imageKey.take(160),
    )

    companion object {
        fun fromMap(map: Map<*, *>): StoryboardScene {
            val rawChars = map["characters"] as? List<*>
            val chars = rawChars?.mapNotNull { it as? String } ?: emptyList()
            return StoryboardScene(
                sceneNumber = (map["sceneNumber"] as? Number)?.toInt() ?: 1,
                title = (map["title"] as? String) ?: "Scene",
                characters = chars,
                background = (map["background"] as? String) ?: "Green Forest",
                action = (map["action"] as? String) ?: "",
                dialogue = (map["dialogue"] as? String) ?: "",
                speaker = (map["speaker"] as? String) ?: "",
                cameraAngle = (map["cameraAngle"] as? String) ?: "Wide Shot",
                expression = (map["expression"] as? String) ?: "Happy",
                soundEffect = (map["soundEffect"] as? String) ?: "Soft breeze",
                durationSec = (map["durationSec"] as? Number)?.toInt() ?: 10,
                timeOfDay = (map["timeOfDay"] as? String) ?: "Day",
                weather = (map["weather"] as? String) ?: "Sunny",
                imageKey = (map["imageKey"] as? String) ?: "",
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CartoonProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Cartoon",
    val synopsis: String = "",
    val prompt: String = "",
    val originalScript: String = "",
    val mode: String = "PROMPT",
    val style: String = "3D Cartoon",
    val aspectRatio: String = "16:9",
    val resolution: String = "HD",
    val targetDurationSec: Int = 60,
    val language: String = "English",
    val voiceStyle: String = "Playful Storyteller",
    val musicMood: String = "Sunny Adventure",
    val environmentSound: String = "Birds & River",
    val status: String = "STORYBOARD_READY",
    val characterNames: List<String> = emptyList(),
    val backgroundCategory: String = "NATURAL",
    val backgroundName: String = "Green Forest",
    val timeOfDay: String = "Day",
    val weather: String = "Sunny",
    val subtitlesEnabled: Boolean = true,
    val sampleArtworkKey: String? = null,
    val scenes: List<StoryboardScene> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "title" to title.trim().ifBlank { "Untitled Cartoon" }.take(120),
            "synopsis" to synopsis.take(500),
            "prompt" to prompt.take(3000),
            "originalScript" to originalScript.take(20000),
            "mode" to if (mode == "SCRIPT") "SCRIPT" else "PROMPT",
            "style" to style.ifBlank { "3D Cartoon" }.take(60),
            "aspectRatio" to if (aspectRatio in listOf("16:9", "9:16", "1:1")) aspectRatio else "16:9",
            "resolution" to if (resolution == "FULL_HD") "FULL_HD" else "HD",
            "targetDurationSec" to targetDurationSec.coerceIn(10, 600),
            "language" to language.ifBlank { "English" }.take(40),
            "voiceStyle" to voiceStyle.ifBlank { "Playful Storyteller" }.take(60),
            "musicMood" to musicMood.ifBlank { "Sunny Adventure" }.take(60),
            "environmentSound" to environmentSound.ifBlank { "Birds & River" }.take(60),
            "status" to if (status in listOf("DRAFT", "STORYBOARD_READY", "EXPORTED")) status else "STORYBOARD_READY",
            "characterNames" to characterNames.take(12),
            "backgroundCategory" to backgroundCategory.ifBlank { "NATURAL" }.take(40),
            "backgroundName" to backgroundName.ifBlank { "Green Forest" }.take(80),
            "timeOfDay" to timeOfDay.ifBlank { "Day" }.take(40),
            "weather" to weather.ifBlank { "Sunny" }.take(40),
            "subtitlesEnabled" to subtitlesEnabled,
            "sampleArtworkKey" to sampleArtworkKey?.take(60),
            "scenes" to scenes.take(20).map { it.toFirestoreMap() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "title" to title.trim().ifBlank { "Untitled Cartoon" }.take(120),
            "synopsis" to synopsis.take(500),
            "prompt" to prompt.take(3000),
            "originalScript" to originalScript.take(20000),
            "mode" to if (mode == "SCRIPT") "SCRIPT" else "PROMPT",
            "style" to style.ifBlank { "3D Cartoon" }.take(60),
            "aspectRatio" to if (aspectRatio in listOf("16:9", "9:16", "1:1")) aspectRatio else "16:9",
            "resolution" to if (resolution == "FULL_HD") "FULL_HD" else "HD",
            "targetDurationSec" to targetDurationSec.coerceIn(10, 600),
            "language" to language.ifBlank { "English" }.take(40),
            "voiceStyle" to voiceStyle.ifBlank { "Playful Storyteller" }.take(60),
            "musicMood" to musicMood.ifBlank { "Sunny Adventure" }.take(60),
            "environmentSound" to environmentSound.ifBlank { "Birds & River" }.take(60),
            "status" to if (status in listOf("DRAFT", "STORYBOARD_READY", "EXPORTED")) status else "STORYBOARD_READY",
            "characterNames" to characterNames.take(12),
            "backgroundCategory" to backgroundCategory.ifBlank { "NATURAL" }.take(40),
            "backgroundName" to backgroundName.ifBlank { "Green Forest" }.take(80),
            "timeOfDay" to timeOfDay.ifBlank { "Day" }.take(40),
            "weather" to weather.ifBlank { "Sunny" }.take(40),
            "subtitlesEnabled" to subtitlesEnabled,
            "sampleArtworkKey" to sampleArtworkKey?.take(60),
            "scenes" to scenes.take(20).map { it.toFirestoreMap() },
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class SavedCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val species: String = "Fox",
    val colorHex: String = "#F07124",
    val outfit: String = "Explorer vest",
    val accessory: String = "Leaf scarf",
    val personality: String = "Cheerful and brave",
    val voiceGender: String = "MALE",
    val voiceStyle: String = "Friendly",
    val voicePitch: Double = 1.0,
    val appearancePrompt: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.trim().ifBlank { species }.take(60),
        "species" to species.ifBlank { "Fox" }.take(40),
        "colorHex" to colorHex.ifBlank { "#F07124" }.take(10),
        "outfit" to outfit.take(80),
        "accessory" to accessory.take(80),
        "personality" to personality.take(120),
        "voiceGender" to if (voiceGender in listOf("MALE", "FEMALE", "ANIMAL")) voiceGender else "MALE",
        "voiceStyle" to voiceStyle.ifBlank { "Friendly" }.take(60),
        "voicePitch" to voicePitch.coerceIn(0.5, 2.0),
        "appearancePrompt" to appearancePrompt.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().ifBlank { species }.take(60),
        "species" to species.ifBlank { "Fox" }.take(40),
        "colorHex" to colorHex.ifBlank { "#F07124" }.take(10),
        "outfit" to outfit.take(80),
        "accessory" to accessory.take(80),
        "personality" to personality.take(120),
        "voiceGender" to if (voiceGender in listOf("MALE", "FEMALE", "ANIMAL")) voiceGender else "MALE",
        "voiceStyle" to voiceStyle.ifBlank { "Friendly" }.take(60),
        "voicePitch" to voicePitch.coerceIn(0.5, 2.0),
        "appearancePrompt" to appearancePrompt.take(500),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class SavedBackground(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "CUSTOM",
    val description: String = "",
    val timeOfDay: String = "Day",
    val weather: String = "Sunny",
    val accentColorHex: String = "#107F55",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.trim().ifBlank { "Custom World" }.take(80),
        "category" to if (category in listOf("NATURAL", "HUMAN", "FANTASY", "CUSTOM")) category else "CUSTOM",
        "description" to description.take(500),
        "timeOfDay" to timeOfDay.ifBlank { "Day" }.take(40),
        "weather" to weather.ifBlank { "Sunny" }.take(40),
        "accentColorHex" to accentColorHex.ifBlank { "#107F55" }.take(10),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class ExportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val formatLabel: String = "Storyboard JSON",
    val aspectRatio: String = "16:9",
    val resolution: String = "HD",
    val durationSec: Int = 60,
    val sceneCount: Int = 1,
    val exportType: String = "STORYBOARD_JSON",
    val createdAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "projectId" to projectId.ifBlank { "local_sample" }.take(128),
        "projectTitle" to projectTitle.ifBlank { "Untitled Cartoon" }.take(120),
        "formatLabel" to formatLabel.ifBlank { "Storyboard JSON" }.take(40),
        "aspectRatio" to if (aspectRatio in listOf("16:9", "9:16", "1:1")) aspectRatio else "16:9",
        "resolution" to if (resolution == "FULL_HD") "FULL_HD" else "HD",
        "durationSec" to durationSec.coerceIn(1, 3600),
        "sceneCount" to sceneCount.coerceIn(0, 100),
        "exportType" to if (exportType in listOf("STORYBOARD_JSON", "SCRIPT_TXT", "MP4_PENDING")) exportType else "STORYBOARD_JSON",
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

data class DirectorChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
)

sealed interface AsyncUiState<out T> {
    data object Loading : AsyncUiState<Nothing>
    data class Success<T>(val data: T) : AsyncUiState<T>
    data class Error(val message: String) : AsyncUiState<Nothing>
}
