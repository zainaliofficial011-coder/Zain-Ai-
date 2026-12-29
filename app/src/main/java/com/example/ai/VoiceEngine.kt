package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice as FirebaseVoice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

private const val TAG = "VoiceEngine"
private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 22_000L

/**
 * Dual-mode Male AI Voice Engine:
 * 1) Real AI Male Vocal via Firebase AI Logic (free-tier gemini-3.1-flash-tts-preview, no API key needed)
 * 2) Automatic offline fallback to Android TextToSpeech tuned for a deep natural male voice.
 */
class VoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var isTtsReady = false
    private var audioJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tempAudioFile: File? = null

    @Volatile
    private var aiPlaying = false

    @Volatile
    private var onDoneCallback: (() -> Unit)? = null

    val isSpeaking: Boolean
        get() = aiPlaying || tts?.isSpeaking == true

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            configureBestMaleVoice()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        onDoneCallback?.invoke()
                        onDoneCallback = null
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        onDoneCallback?.invoke()
                        onDoneCallback = null
                    }
                }
            })
        }
    }

    private fun configureBestMaleVoice() {
        val engine = tts ?: return
        val preferredLocales = listOf(
            Locale("ur", "PK"),
            Locale("hi", "IN"),
            Locale("en", "PK"),
            Locale("en", "IN"),
            Locale("en", "US")
        )
        val maleHints = listOf("male", "-m", "iom", "rjs", "tpd", "hid", "ene", "enc", "gpd")
        val femaleHints = listOf("female", "sfg", "tpf", "hie", "iob", "iog", "iol")
        val voices = engine.voices ?: emptySet()

        var selected: Voice? = null
        for (loc in preferredLocales) {
            val candidates = voices.filter {
                it.locale.language.equals(loc.language, true) &&
                    (loc.country.isEmpty() || it.locale.country.equals(loc.country, true))
            }
            if (candidates.isNotEmpty()) {
                selected = candidates.maxByOrNull { v ->
                    val name = v.name.lowercase()
                    var score = v.quality
                    if (maleHints.any { name.contains(it) }) score += 500
                    if (femaleHints.any { name.contains(it) }) score -= 500
                    score
                }
                break
            }
        }

        if (selected != null) {
            engine.voice = selected
        } else {
            engine.language = Locale.US
        }
        engine.setPitch(0.86f)
        engine.setSpeechRate(0.98f)
    }

    fun speak(
        text: String,
        onStart: ((usedAiVoice: Boolean) -> Unit)? = null,
        onDone: (() -> Unit)? = null
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        stop()
        onDoneCallback = onDone

        val useAiVoice = prefs.getBoolean(AssistantPrefs.KEY_USE_AI_VOICE, true)
        val voiceName = prefs.getString(AssistantPrefs.KEY_MALE_VOICE, "Charon")
            .orEmpty().ifEmpty { "Charon" }

        if (useAiVoice) {
            audioJob = scope.launch {
                val played = trySpeakWithFirebaseTts(clean, voiceName, onStart)
                if (!played) {
                    mainHandler.post { speakLocalMaleTts(clean, onStart) }
                }
            }
        } else {
            speakLocalMaleTts(clean, onStart)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun trySpeakWithFirebaseTts(
        text: String,
        voiceName: String,
        onStart: ((usedAiVoice: Boolean) -> Unit)?
    ): Boolean {
        return try {
            if (!ensureFirebaseInitialized(appContext)) {
                Log.w(TAG, "FirebaseApp not initialized; using local deep male TTS fallback.")
                return false
            }
            val ttsModel = Firebase.ai.generativeModel(
                modelName = TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = FirebaseVoice(voiceName = voiceName))
                }
            )

            val prompt = "Speak warmly in a natural deep Pakistani male friend voice: ${text.take(450)}"
            val stream = ByteArrayOutputStream()
            var sampleRate = 24000

            withTimeout(TTS_TIMEOUT_MS) {
                val response = ttsModel.generateContent(prompt)
                for (candidate in response.candidates) {
                    for (part in candidate.content.parts) {
                        if (part is InlineDataPart) {
                            val mime = part.mimeType
                            Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull()?.let {
                                sampleRate = it
                            }
                            stream.write(part.inlineData)
                        }
                    }
                }
            }

            val bytes = stream.toByteArray()
            if (bytes.isEmpty()) return false

            aiPlaying = true
            mainHandler.post { onStart?.invoke(true) }

            val isWav = bytes.size > 44 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()

            if (isWav) {
                playWavBytes(bytes)
            } else {
                playPcmBytes(bytes, sampleRate)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase AI TTS unavailable, falling back to local male TTS", e)
            aiPlaying = false
            false
        }
    }

    private fun playPcmBytes(pcm: ByteArray, sampleRate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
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

        audioTrack = track
        try {
            track.play()
            var offset = 0
            while (offset < pcm.size && aiPlaying) {
                val len = (pcm.size - offset).coerceAtMost(minBuf)
                val written = track.write(pcm, offset, len)
                if (written <= 0) break
                offset += written
            }
            if (aiPlaying) track.stop()
        } catch (e: Exception) {
            Log.w(TAG, "PCM playback interrupted", e)
        } finally {
            try {
                track.release()
            } catch (_: Exception) {
            }
            if (audioTrack === track) audioTrack = null
            aiPlaying = false
            mainHandler.post {
                onDoneCallback?.invoke()
                onDoneCallback = null
            }
        }
    }

    private fun playWavBytes(wav: ByteArray) {
        val file = File(appContext.cacheDir, "zain_tts_${System.currentTimeMillis()}.wav")
        file.writeBytes(wav)
        tempAudioFile = file
        mainHandler.post {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        cleanupMediaPlayer()
                        aiPlaying = false
                        onDoneCallback?.invoke()
                        onDoneCallback = null
                    }
                    setOnErrorListener { _, _, _ ->
                        cleanupMediaPlayer()
                        aiPlaying = false
                        onDoneCallback?.invoke()
                        onDoneCallback = null
                        true
                    }
                    prepare()
                    start()
                }
            } catch (e: Exception) {
                Log.w(TAG, "WAV playback failed", e)
                cleanupMediaPlayer()
                aiPlaying = false
                onDoneCallback?.invoke()
                onDoneCallback = null
            }
        }
    }

    private fun speakLocalMaleTts(
        text: String,
        onStart: ((usedAiVoice: Boolean) -> Unit)?
    ) {
        if (!isTtsReady) {
            onDoneCallback?.invoke()
            onDoneCallback = null
            return
        }
        onStart?.invoke(false)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zain_local_${System.currentTimeMillis()}")
    }

    private fun cleanupMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            tempAudioFile?.delete()
        } catch (_: Exception) {
        }
        tempAudioFile = null
    }

    fun stop() {
        aiPlaying = false
        audioJob?.cancel()
        audioJob = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
        mainHandler.post { cleanupMediaPlayer() }
        tts?.stop()
    }

    fun shutdown() {
        stop()
        scope.cancel()
        tts?.shutdown()
        tts = null
        isTtsReady = false
    }
}
