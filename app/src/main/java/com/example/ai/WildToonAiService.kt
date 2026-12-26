package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.CartoonProject
import com.example.data.SavedCharacter
import com.example.data.StoryboardScene
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "WildToonAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class WildToonAiService {
    private val sceneSchema = Schema.obj(
        properties = mapOf(
            "sceneNumber" to Schema.integer(description = "1-based sequential scene number"),
            "title" to Schema.string(description = "Short vivid scene title"),
            "characters" to Schema.array(
                items = Schema.string(),
                description = "Animal character names appearing in this scene"
            ),
            "background" to Schema.string(description = "Specific environment background name"),
            "action" to Schema.string(description = "Character movements, interactions, and animation cues"),
            "dialogue" to Schema.string(description = "Spoken line for this scene"),
            "speaker" to Schema.string(description = "Speaking animal character name"),
            "cameraAngle" to Schema.string(description = "Wide Shot, Close-Up, Tracking Pan, Low Hero Angle, or Bird's-Eye View"),
            "expression" to Schema.string(description = "Facial expression like Happy, Excited, Surprised, Curious"),
            "soundEffect" to Schema.string(description = "Short SFX cue like River splash, Chimes, Footsteps"),
            "durationSec" to Schema.integer(description = "Scene duration in seconds between 5 and 20"),
            "timeOfDay" to Schema.string(description = "Day, Sunrise, Sunset, or Night"),
            "weather" to Schema.string(description = "Sunny, Clear, Rainy, Snowy, Windy, Foggy, or Magical Glow"),
        )
    )

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy original cartoon title"),
            "synopsis" to Schema.string(description = "Concise 1-2 sentence story summary"),
            "scenes" to Schema.array(
                items = sceneSchema,
                description = "Ordered list of 4 to 6 storyboard scenes"
            ),
        )
    )

    private fun storyboardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun singleSceneConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sceneSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryStoryboardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = storyboardConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You are WildToon AI's animation storyboard director. Create joyful, original, family-friendly animal cartoon storyboards. Never copy copyrighted characters. Return valid JSON matching the schema.")
            },
        )
    }

    private val fallbackStoryboardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = storyboardConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You are WildToon AI's animation storyboard director. Create joyful, original, family-friendly animal cartoon storyboards. Never copy copyrighted characters. Return valid JSON matching the schema.")
            },
        )
    }

    private val primarySceneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = singleSceneConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You regenerate one single animation storyboard scene while keeping characters visually and emotionally consistent.")
            },
        )
    }

    private val fallbackSceneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = singleSceneConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You regenerate one single animation storyboard scene while keeping characters visually and emotionally consistent.")
            },
        )
    }

    private val primaryDirectorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You are the WildToon AI Story Director, a friendly voice & chat companion who helps creators brainstorm original animal cartoon stories, scenes, dialogues, camera angles, lighting, and character personalities. Keep replies lively, concise (2-4 sentences), and actionable.")
            },
        )
    }

    private val fallbackDirectorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You are the WildToon AI Story Director, a friendly voice & chat companion who helps creators brainstorm original animal cartoon stories, scenes, dialogues, camera angles, lighting, and character personalities. Keep replies lively, concise (2-4 sentences), and actionable.")
            },
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateStoryboardFromPrompt(
        prompt: String,
        selectedCharacters: List<String>,
        customCharacterNotes: List<SavedCharacter>,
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
    ): Result<CartoonProject> {
        return try {
            val desiredScenes = when {
                targetDurationSec <= 35 -> 3
                targetDurationSec <= 75 -> 4
                targetDurationSec <= 180 -> 6
                else -> 8
            }
            val castDetails = if (customCharacterNotes.isNotEmpty()) {
                customCharacterNotes.joinToString("; ") {
                    "${it.name} (${it.species}, ${it.personality}, outfit: ${it.outfit}, accessory: ${it.accessory})"
                }
            } else {
                selectedCharacters.joinToString(", ").ifBlank { "Baby Elephant, Clever Monkey" }
            }

            val aiPrompt = """
                Create an original $style animal cartoon storyboard in $language.
                User idea: $prompt
                Cast: $castDetails
                Primary setting: $backgroundName ($backgroundCategory), Time of Day: $timeOfDay, Weather: $weather
                Target duration: ${targetDurationSec}s across EXACTLY $desiredScenes scenes.
                Dialogue language: $language (write every spoken dialogue line naturally in $language).
                Keep character appearances and personalities strictly consistent across every scene.
            """.trimIndent()

            val jsonString = runWithFallback(primaryStoryboardModel, fallbackStoryboardModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(aiPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty storyboard."))
            }

            val root = JSONObject(jsonString)
            val scenes = parseScenesArray(root.optJSONArray("scenes"), backgroundName, timeOfDay, weather)
            val project = CartoonProject(
                id = "draft_${System.currentTimeMillis()}",
                title = root.optString("title", "WildToon Adventure").take(120),
                synopsis = root.optString("synopsis", prompt.take(200)).take(500),
                prompt = prompt,
                originalScript = "",
                mode = "PROMPT",
                style = style,
                aspectRatio = aspectRatio,
                resolution = resolution,
                targetDurationSec = targetDurationSec,
                language = language,
                voiceStyle = voiceStyle,
                musicMood = musicMood,
                environmentSound = environmentSound,
                status = "STORYBOARD_READY",
                characterNames = selectedCharacters.ifEmpty { listOf("Elephant", "Monkey") },
                backgroundCategory = backgroundCategory,
                backgroundName = backgroundName,
                timeOfDay = timeOfDay,
                weather = weather,
                subtitlesEnabled = true,
                scenes = scenes,
            )
            Result.success(project)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Storyboard generation timed out", e)
            Result.failure(Exception("Generation timed out. Please try a shorter prompt or retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Storyboard generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeScriptToStoryboard(
        script: String,
        characterRoleMap: Map<String, String>,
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
    ): Result<CartoonProject> {
        return try {
            val mappingLine = if (characterRoleMap.isEmpty()) {
                "Auto-assign fitting animal species to every speaking role."
            } else {
                characterRoleMap.entries.joinToString(", ") { "${it.key} -> ${it.value}" }
            }

            val aiPrompt = """
                Break down this user script into individual cartoon storyboard scenes.
                CRITICAL RULE: PRESERVE the user's ORIGINAL story and dialogue VERBATIM without changing wording.
                Role assignments: $mappingLine
                Animation style: $style
                Default background: $defaultBackground ($backgroundCategory), Time: $timeOfDay, Weather: $weather
                Language: $language
                Script:
                $script
            """.trimIndent()

            val jsonString = runWithFallback(primaryStoryboardModel, fallbackStoryboardModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(aiPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty script breakdown."))
            }

            val root = JSONObject(jsonString)
            val scenes = parseScenesArray(root.optJSONArray("scenes"), defaultBackground, timeOfDay, weather)
            val detectedChars = scenes.flatMap { it.characters }.distinct().take(12)
                .ifEmpty { characterRoleMap.values.distinct().take(12) }
            val totalDuration = scenes.sumOf { it.durationSec }.coerceIn(10, 600)

            val project = CartoonProject(
                id = "draft_${System.currentTimeMillis()}",
                title = root.optString("title", "My Script Cartoon").take(120),
                synopsis = root.optString("synopsis", "Adapted directly from your original script.").take(500),
                prompt = "",
                originalScript = script,
                mode = "SCRIPT",
                style = style,
                aspectRatio = aspectRatio,
                resolution = resolution,
                targetDurationSec = totalDuration,
                language = language,
                voiceStyle = voiceStyle,
                musicMood = musicMood,
                environmentSound = environmentSound,
                status = "STORYBOARD_READY",
                characterNames = detectedChars.ifEmpty { listOf("Fox", "Rabbit") },
                backgroundCategory = backgroundCategory,
                backgroundName = defaultBackground,
                timeOfDay = timeOfDay,
                weather = weather,
                subtitlesEnabled = true,
                scenes = scenes,
            )
            Result.success(project)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Script analysis timed out", e)
            Result.failure(Exception("Script analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Script analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun regenerateSingleScene(
        project: CartoonProject,
        sceneIndex: Int,
        instruction: String,
    ): Result<StoryboardScene> {
        return try {
            val current = project.scenes[sceneIndex]
            val aiPrompt = """
                Regenerate Scene ${current.sceneNumber} of "${project.title}" (${project.style}, language: ${project.language}).
                Consistent cast: ${project.characterNames.joinToString(", ")}.
                Previous scene: title="${current.title}", background="${current.background}", dialogue="${current.dialogue}", action="${current.action}".
                Improvement request: ${instruction.ifBlank { "Make the animation action livelier and the dialogue more charming." }}
                Keep sceneNumber=${current.sceneNumber}.
            """.trimIndent()

            val jsonString = runWithFallback(primarySceneModel, fallbackSceneModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(aiPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty scene."))
            }

            val obj = JSONObject(jsonString)
            val parsed = parseSceneObject(obj, current.sceneNumber, current.background, current.timeOfDay, current.weather)
            Result.success(parsed.copy(imageKey = current.imageKey))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Scene regeneration timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Single scene regeneration failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateArtwork(
        promptText: String,
        aspectRatio: String = "16:9",
        referenceBitmap: Bitmap? = null,
    ): Result<Bitmap> {
        return try {
            val targetRatio = when (aspectRatio) {
                "9:16" -> AspectRatio.PORTRAIT_9x16
                "1:1" -> AspectRatio.SQUARE_1x1
                else -> AspectRatio.LANDSCAPE_16x9
            }
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-nano-banana-2.1",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(targetRatio)
                        .setImageSize(ImageSize.SIZE_1K)
                        .build()
                }
            )
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                if (referenceBitmap != null) {
                    model.generateContent(
                        content {
                            image(referenceBitmap)
                            text("Keep the exact same animal character designs and colors as in the reference image. $promptText")
                        }
                    )
                } else {
                    model.generateContent(promptText)
                }
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image

            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("The image model returned no artwork for this prompt."))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Artwork generation timed out after 60 seconds."))
        } catch (e: QuotaExceededException) {
            Result.failure(Exception("Image quota reached. Please ensure your Firebase project is on the Blaze plan or try again later."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun chatWithDirector(
        historyPairs: List<Pair<Boolean, String>>,
        userMessage: String,
    ): Result<String> {
        return try {
            val historyContent = historyPairs.map { (isUser, msg) ->
                content(if (isUser) "user" else "model") { text(msg) }
            }
            val reply = runWithFallback(primaryDirectorModel, fallbackDirectorModel) { model ->
                val chat = model.startChat(history = historyContent)
                val sb = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (reply.isNotBlank()) {
                Result.success(reply.trim())
            } else {
                Result.failure(IllegalStateException("Director returned an empty message."))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Story Director timed out. Please ask again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Director chat failed", e)
            Result.failure(e)
        }
    }

    private fun parseScenesArray(
        array: JSONArray?,
        defaultBg: String,
        defaultTime: String,
        defaultWeather: String,
    ): List<StoryboardScene> {
        if (array == null || array.length() == 0) {
            return listOf(
                StoryboardScene(
                    sceneNumber = 1,
                    title = "Opening Scene",
                    characters = listOf("Fox"),
                    background = defaultBg,
                    action = "Characters enter cheerfully.",
                    dialogue = "What a wonderful day for an adventure!",
                    speaker = "Fox",
                    cameraAngle = "Wide Shot",
                    expression = "Happy",
                    soundEffect = "Gentle breeze",
                    durationSec = 10,
                    timeOfDay = defaultTime,
                    weather = defaultWeather,
                )
            )
        }
        return (0 until array.length()).map { idx ->
            parseSceneObject(array.getJSONObject(idx), idx + 1, defaultBg, defaultTime, defaultWeather)
        }
    }

    private fun parseSceneObject(
        obj: JSONObject,
        fallbackNumber: Int,
        defaultBg: String,
        defaultTime: String,
        defaultWeather: String,
    ): StoryboardScene {
        val charsJson = obj.optJSONArray("characters")
        val chars = if (charsJson != null) {
            (0 until charsJson.length()).mapNotNull { charsJson.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()
        return StoryboardScene(
            sceneNumber = obj.optInt("sceneNumber", fallbackNumber).coerceAtLeast(1),
            title = obj.optString("title", "Scene $fallbackNumber"),
            characters = chars,
            background = obj.optString("background", defaultBg).ifBlank { defaultBg },
            action = obj.optString("action", ""),
            dialogue = obj.optString("dialogue", ""),
            speaker = obj.optString("speaker", chars.firstOrNull().orEmpty()),
            cameraAngle = obj.optString("cameraAngle", "Wide Shot"),
            expression = obj.optString("expression", "Happy"),
            soundEffect = obj.optString("soundEffect", "Soft breeze"),
            durationSec = obj.optInt("durationSec", 10).coerceIn(4, 60),
            timeOfDay = obj.optString("timeOfDay", defaultTime),
            weather = obj.optString("weather", defaultWeather),
        )
    }
}
