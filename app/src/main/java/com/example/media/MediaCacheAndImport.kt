package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Xml
import com.example.data.CartoonProject
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

object MediaCacheAndImport {
    private const val MEDIA_DIR = "wildtoon_media"

    fun saveBitmapToLocalCache(context: Context, key: String, bitmap: Bitmap): String {
        val dir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
        val safeKey = key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_") + ".png"
        val file = File(dir, safeKey)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        return safeKey
    }

    fun loadBitmapFromLocalCache(context: Context, key: String): Bitmap? {
        if (key.isBlank()) return null
        val file = File(File(context.filesDir, MEDIA_DIR), key)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun copyUriImageToLocalCache(context: Context, uri: Uri, key: String): String? {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return null
            stream.use {
                val bmp = BitmapFactory.decodeStream(it) ?: return null
                saveBitmapToLocalCache(context, key, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Reads plain text (.txt) or Word (.docx word/document.xml) scripts via SAF zero-permission Uri.
     */
    fun readScriptFromUri(context: Context, uri: Uri): Result<String> {
        return try {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val name = uri.lastPathSegment.orEmpty().lowercase()
            val isDocx = mime.contains("wordprocessingml") || name.endsWith(".docx")

            if (isDocx) {
                val extracted = context.contentResolver.openInputStream(uri)?.use { input ->
                    extractDocxText(input)
                } ?: return Result.failure(IllegalStateException("Unable to open selected DOCX file."))
                if (extracted.isBlank()) {
                    Result.failure(IllegalStateException("The selected DOCX file appears to be empty."))
                } else {
                    Result.success(extracted)
                }
            } else {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                } ?: return Result.failure(IllegalStateException("Unable to read selected text file."))
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("The selected file is empty."))
                } else {
                    Result.success(text.take(20000))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractDocxText(inputStream: java.io.InputStream): String {
        val sb = StringBuilder()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val parser = Xml.newPullParser()
                    parser.setInput(zip, "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                if (parser.name == "t") {
                                    sb.append(parser.nextText())
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "p") {
                                    sb.append('\n')
                                }
                            }
                        }
                        event = parser.next()
                    }
                    break
                }
                entry = zip.nextEntry
            }
        }
        return sb.toString().trim().take(20000)
    }

    fun buildStoryboardJson(project: CartoonProject): String {
        val scenesArray = JSONArray()
        project.scenes.forEach { scene ->
            scenesArray.put(
                JSONObject().apply {
                    put("sceneNumber", scene.sceneNumber)
                    put("title", scene.title)
                    put("characters", JSONArray(scene.characters))
                    put("background", scene.background)
                    put("action", scene.action)
                    put("speaker", scene.speaker)
                    put("dialogue", scene.dialogue)
                    put("cameraAngle", scene.cameraAngle)
                    put("expression", scene.expression)
                    put("soundEffect", scene.soundEffect)
                    put("durationSec", scene.durationSec)
                    put("timeOfDay", scene.timeOfDay)
                    put("weather", scene.weather)
                }
            )
        }
        return JSONObject().apply {
            put("app", "WildToon AI")
            put("title", project.title)
            put("synopsis", project.synopsis)
            put("style", project.style)
            put("aspectRatio", project.aspectRatio)
            put("resolution", project.resolution)
            put("language", project.language)
            put("voiceStyle", project.voiceStyle)
            put("musicMood", project.musicMood)
            put("environmentSound", project.environmentSound)
            put("scenes", scenesArray)
        }.toString(2)
    }

    fun buildScriptText(project: CartoonProject): String = buildString {
        appendLine("WILDTOON AI SCRIPT — ${project.title}")
        appendLine("Style: ${project.style} | Format: ${project.aspectRatio} ${project.resolution} | Language: ${project.language}")
        appendLine()
        if (project.originalScript.isNotBlank()) {
            appendLine("--- ORIGINAL SCRIPT ---")
            appendLine(project.originalScript)
            appendLine()
        }
        appendLine("--- STORYBOARD SCENES ---")
        project.scenes.forEach { s ->
            appendLine("SCENE ${s.sceneNumber}: ${s.title} (${s.durationSec}s)")
            appendLine("Setting: ${s.background} | ${s.timeOfDay} | ${s.weather} | Camera: ${s.cameraAngle}")
            appendLine("Action: ${s.action} [Expression: ${s.expression}, SFX: ${s.soundEffect}]")
            if (s.dialogue.isNotBlank()) {
                appendLine("${s.speaker.ifBlank { "NARRATOR" }}: \"${s.dialogue}\"")
            }
            appendLine()
        }
    }

    fun shareText(context: Context, title: String, content: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        val chooser = Intent.createChooser(sendIntent, "Share $title")
        context.startActivity(chooser)
    }
}
