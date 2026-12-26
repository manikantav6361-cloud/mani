package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

class StudioAudioEngine(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @Volatile
    private var ambientPlaying = false
    private var ambientThread: Thread? = null

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isReady = true
            tts?.language = Locale.US
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }
            })
        }
    }

    private fun resolveLocale(language: String): Locale = when (language.lowercase()) {
        "kannada" -> Locale("kn", "IN")
        "hindi" -> Locale("hi", "IN")
        "telugu" -> Locale("te", "IN")
        "tamil" -> Locale("ta", "IN")
        "spanish" -> Locale("es", "ES")
        "french" -> Locale("fr", "FR")
        else -> Locale.US
    }

    fun speak(
        text: String,
        language: String = "English",
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f,
    ) {
        val engine = tts ?: return
        if (!isReady || text.isBlank()) return
        val locale = resolveLocale(language)
        val availability = engine.isLanguageAvailable(locale)
        engine.language = if (availability >= TextToSpeech.LANG_AVAILABLE) locale else Locale.US
        engine.setPitch(pitch.coerceIn(0.6f, 1.8f))
        engine.setSpeechRate(speechRate.coerceIn(0.7f, 1.4f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wildtoon_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    /**
     * Plays a gentle built-in procedural music/mood pad via AudioTrack (clearly labeled as Studio Synth Preview).
     */
    fun startAmbientMusic(mood: String) {
        stopAmbientMusic()
        if (mood.equals("None", ignoreCase = true)) return
        ambientPlaying = true
        val notes = when {
            mood.contains("Magical", ignoreCase = true) -> doubleArrayOf(392.0, 493.88, 587.33, 659.25)
            mood.contains("Bouncy", ignoreCase = true) -> doubleArrayOf(329.63, 392.0, 523.25, 440.0)
            mood.contains("Heroic", ignoreCase = true) -> doubleArrayOf(293.66, 369.99, 440.0, 587.33)
            mood.contains("Quiet", ignoreCase = true) -> doubleArrayOf(261.63, 329.63, 392.0, 329.63)
            else -> doubleArrayOf(261.63, 329.63, 392.0, 493.88)
        }
        ambientThread = thread(start = true, isDaemon = true, name = "WildToonSynth") {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
                val chunk = ShortArray(1024)
                var sampleIdx = 0L
                while (ambientPlaying) {
                    val noteIdx = ((sampleIdx / (sampleRate * 2)) % notes.size).toInt()
                    val freq = notes[noteIdx]
                    val nextFreq = notes[(noteIdx + 1) % notes.size]
                    for (i in chunk.indices) {
                        val t = (sampleIdx + i).toDouble() / sampleRate
                        val phase = t % 2.0
                        val env = sin(PI * (phase / 2.0)).coerceIn(0.0, 1.0)
                        val wave = 0.55 * sin(2 * PI * freq * t) + 0.25 * sin(2 * PI * (nextFreq / 2.0) * t)
                        chunk[i] = (wave * env * 1200.0).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    sampleIdx += chunk.size
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Exception) {
                // Swallow audio teardown errors gracefully
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopAmbientMusic() {
        ambientPlaying = false
        ambientThread?.interrupt()
        ambientThread = null
    }

    fun release() {
        stopAmbientMusic()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
