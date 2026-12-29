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
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "VoiceEngine"

/**
 * Free Dual-Mode Male Vocal Engine:
 * 1) Free Gemini AI Male Vocal via Google AI Studio REST when a Google AI Studio key is active & AI Vocal is enabled.
 * 2) Free Offline Deep Male Voice via Android TextToSpeech (works with Groq, Google AI Studio, or offline with zero API key).
 */
class VoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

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

    @Volatile
    private var pendingLocalSpeech: Pair<String, ((Boolean) -> Unit)?>? = null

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
            pendingLocalSpeech?.let { (queuedText, queuedOnStart) ->
                pendingLocalSpeech = null
                speakLocalMaleTts(queuedText, queuedOnStart)
            }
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
        val apiKey = prefs.getString(AssistantPrefs.KEY_API_KEY, "").orEmpty().trim()
        val providerName = prefs.getString(AssistantPrefs.KEY_PROVIDER, AiProvider.GOOGLE_AI_STUDIO.name)
        val baseUrl = prefs.getString(AssistantPrefs.KEY_BASE_URL, "")
            .orEmpty().trim().trimEnd('/').ifEmpty { AiProvider.GOOGLE_AI_STUDIO.defaultBaseUrl }
        val voiceName = prefs.getString(AssistantPrefs.KEY_MALE_VOICE, "Charon")
            .orEmpty().ifEmpty { "Charon" }

        val canUseGoogleTts = useAiVoice &&
            apiKey.isNotEmpty() &&
            (providerName == AiProvider.GOOGLE_AI_STUDIO.name ||
                baseUrl.contains("generativelanguage.googleapis.com", ignoreCase = true))

        if (canUseGoogleTts) {
            audioJob = scope.launch {
                val played = trySpeakWithGoogleTts(apiKey, baseUrl, clean, voiceName, onStart)
                if (!played) {
                    mainHandler.post { speakLocalMaleTts(clean, onStart) }
                }
            }
        } else {
            speakLocalMaleTts(clean, onStart)
        }
    }

    private fun trySpeakWithGoogleTts(
        apiKey: String,
        baseUrl: String,
        text: String,
        voiceName: String,
        onStart: ((usedAiVoice: Boolean) -> Unit)?
    ): Boolean {
        val ttsModel = prefs.getString(AssistantPrefs.KEY_TTS_MODEL, VoiceProfiles.DEFAULT_TTS_MODEL)
            .orEmpty().trim().ifEmpty { VoiceProfiles.DEFAULT_TTS_MODEL }

        val rootUrl = if (baseUrl.contains("generativelanguage.googleapis.com", ignoreCase = true)) {
            baseUrl.substringBefore("/models").trimEnd('/')
        } else {
            AiProvider.GOOGLE_AI_STUDIO.defaultBaseUrl
        }
        val url = "$rootUrl/models/$ttsModel:generateContent"

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put(
                                "text",
                                "Say in a warm, natural deep Pakistani male friend voice: ${text.take(450)}"
                            )
                        )
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voiceName)
                            )
                        )
                    )
            )
        }

        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Google TTS HTTP ${resp.code}, using free local male TTS fallback")
                    return false
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val inline = json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getJSONObject("inlineData")

                val mime = inline.optString("mimeType", "audio/L16;codec=pcm;rate=24000")
                val b64 = inline.optString("data", "")
                if (b64.isEmpty()) return false
                val bytes = Base64.decode(b64, Base64.DEFAULT)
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
                    val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
                    playPcmBytes(bytes, rate)
                }
                true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Google AI TTS unavailable, falling back to free local male TTS", e)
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
            pendingLocalSpeech = text to onStart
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
        pendingLocalSpeech = null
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
