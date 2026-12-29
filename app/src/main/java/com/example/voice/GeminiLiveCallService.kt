package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AiProvider
import com.example.ai.AssistantPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class GeminiLiveCallStatus(
    val phase: Phase = Phase.IDLE,
    val message: String = ""
) {
    enum class Phase {
        IDLE,
        CONNECTING,
        CONNECTED,
        FAILED
    }

    val isActive: Boolean
        get() = phase == Phase.CONNECTING || phase == Phase.CONNECTED
}

class GeminiLiveCallService : Service() {

    companion object {
        const val ACTION_STOP = "com.example.voice.STOP_GEMINI_LIVE_CALL"
        private const val CHANNEL_ID = "zain_gemini_live_call"
        private const val NOTIFICATION_ID = 1003
        private const val MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"
        private const val INPUT_RATE = 16_000
        private const val OUTPUT_RATE = 24_000
        private const val FRAME_BYTES = 3_200
        private val _callStatus = MutableStateFlow(GeminiLiveCallStatus())
        val callStatus: StateFlow<GeminiLiveCallStatus> = _callStatus.asStateFlow()
    }

    private val running = AtomicBoolean(false)
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val audioQueue = LinkedBlockingQueue<ByteArray>(64)
    private val handler = Handler(Looper.getMainLooper())
    private val setupTimeout = Runnable {
        if (_callStatus.value.phase == GeminiLiveCallStatus.Phase.CONNECTING) {
            failAndStop("Gemini Live ne waqt par connect nahi kiya. Internet aur API key check karein.")
        }
    }

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var echoCanceler: AcousticEchoCanceler? = null

    private var inputThread: Thread? = null
    private var outputThread: Thread? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCall()
            stopSelf()
            return START_NOT_STICKY
        }
        if (running.get()) return START_NOT_STICKY
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            failAndStop("Microphone permission zaroori hai.")
            return START_NOT_STICKY
        }

        val prefs = getSharedPreferences(AssistantPrefs.NAME, MODE_PRIVATE)
        val provider = prefs.getString(AssistantPrefs.KEY_PROVIDER, AiProvider.GOOGLE_AI_STUDIO.name)
        val apiKey = prefs.getString(AssistantPrefs.KEY_API_KEY, "").orEmpty().trim()
        if (provider != AiProvider.GOOGLE_AI_STUDIO.name || apiKey.isEmpty()) {
            failAndStop("Gemini Live ke liye Google AI Studio select karke API key save karein.")
            return START_NOT_STICKY
        }

        try {
            val notification = buildNotification("Gemini Live se connect ho raha hai")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            failAndStop("Background call start nahi ho saki: ${e.localizedMessage ?: "permission check karein"}")
            return START_NOT_STICKY
        }

        running.set(true)
        _callStatus.value = GeminiLiveCallStatus(
            GeminiLiveCallStatus.Phase.CONNECTING,
            "Gemini Live se connect ho raha hai..."
        )
        handler.postDelayed(setupTimeout, 30_000L)
        connect(apiKey)
        return START_NOT_STICKY
    }

    private fun connect(apiKey: String) {
        val url = "https://generativelanguage.googleapis.com"
            .toHttpUrl()
            .newBuilder()
            .addPathSegments("ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent")
            .addQueryParameter("key", apiKey)
            .build()
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val voiceName = getSharedPreferences(AssistantPrefs.NAME, MODE_PRIVATE)
                    .getString(AssistantPrefs.KEY_MALE_VOICE, "Charon")
                    .orEmpty()
                    .ifBlank { "Charon" }
                val setup = JSONObject().put(
                    "setup",
                    JSONObject()
                        .put("model", "models/$MODEL")
                        .put(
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
                        .put(
                            "systemInstruction",
                            JSONObject().put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put(
                                        "text",
                                        "You are Zain, a warm and helpful Pakistani voice assistant. " +
                                            "Speak naturally in concise Roman Urdu or English. " +
                                            "This is a live voice conversation; answer the user directly."
                                    )
                                )
                            )
                        )
                )
                if (!webSocket.send(setup.toString())) {
                    failAndStop("Gemini Live setup message send nahi hua.")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    if (root.has("error")) {
                        val detail = root.optJSONObject("error")
                            ?.optString("message")
                            .orEmpty()
                            .take(180)
                        failAndStop(detail.ifBlank { "Gemini Live ne request reject kar di." })
                        return
                    }
                    if (root.has("setupComplete")) {
                        handler.removeCallbacks(setupTimeout)
                        startAudio()
                        return
                    }

                    val serverContent = root.optJSONObject("serverContent") ?: return
                    if (serverContent.optBoolean("interrupted")) {
                        audioQueue.clear()
                        audioTrack?.let { track ->
                            try {
                                track.pause()
                                track.flush()
                                track.play()
                            } catch (_: IllegalStateException) {
                                failAndStop("Audio playback restart nahi ho saka.")
                            }
                        }
                    }

                    val parts = serverContent.optJSONObject("modelTurn")
                        ?.optJSONArray("parts") ?: return
                    for (index in 0 until parts.length()) {
                        val inlineData = parts.optJSONObject(index)?.optJSONObject("inlineData") ?: continue
                        val encoded = inlineData.optString("data")
                        if (encoded.isNotEmpty()) {
                            val bytes = Base64.decode(encoded, Base64.DEFAULT)
                            if (bytes.isNotEmpty() && !audioQueue.offer(bytes)) {
                                audioQueue.poll()
                                audioQueue.offer(bytes)
                            }
                        }
                    }
                } catch (e: Exception) {
                    failAndStop("Gemini Live response samajh nahi aaya: ${e.localizedMessage ?: "invalid response"}")
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                failAndStop("Gemini Live ne unsupported binary response bheja.")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (running.get()) {
                    failAndStop("Gemini Live connection fail: ${t.localizedMessage ?: "network ya API key check karein"}")
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (running.get()) failAndStop("Gemini Live call disconnect ho gayi.")
            }
        })
    }

    private fun startAudio() {
        if (!running.get() || audioRecord != null) return
        try {
            val inputFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(INPUT_RATE)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()
            val minInputBuffer = AudioRecord.getMinBufferSize(
                INPUT_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            check(minInputBuffer > 0) { "Microphone audio format available nahi." }
            val record = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioFormat(inputFormat)
                .setBufferSizeInBytes(maxOf(minInputBuffer * 2, FRAME_BYTES * 2))
                .build()
            check(record.state == AudioRecord.STATE_INITIALIZED) { "Microphone initialize nahi hua." }

            val outputFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(OUTPUT_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val minOutputBuffer = AudioTrack.getMinBufferSize(
                OUTPUT_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            check(minOutputBuffer > 0) { "Audio output format available nahi." }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(outputFormat)
                .setBufferSizeInBytes(maxOf(minOutputBuffer * 2, 8_192))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            check(track.state == AudioTrack.STATE_INITIALIZED) { "Audio playback initialize nahi hua." }

            audioRecord = record
            audioTrack = track
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
            }

            track.play()
            record.startRecording()
            _callStatus.value = GeminiLiveCallStatus(
                GeminiLiveCallStatus.Phase.CONNECTED,
                "Gemini Live call chal rahi hai. App background kar sakte hain."
            )
            updateNotification("Live call active — stop karne ke liye notification use karein")
            startAudioThreads(record, track)
        } catch (e: Exception) {
            failAndStop("Audio start nahi hua: ${e.localizedMessage ?: "microphone/audio check karein"}")
        }
    }

    private fun startAudioThreads(record: AudioRecord, track: AudioTrack) {
        outputThread = Thread({
            while (running.get() || audioQueue.isNotEmpty()) {
                val chunk = try {
                    audioQueue.poll(200, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    break
                } ?: continue
                var offset = 0
                while (offset < chunk.size && running.get()) {
                    val written = track.write(
                        chunk,
                        offset,
                        chunk.size - offset,
                        AudioTrack.WRITE_BLOCKING
                    )
                    if (written <= 0) break
                    offset += written
                }
            }
        }, "GeminiLiveAudioOutput").apply { start() }

        inputThread = Thread({
            val buffer = ByteArray(FRAME_BYTES)
            while (running.get()) {
                val count = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (count > 0 && running.get()) {
                    val audio = Base64.encodeToString(buffer.copyOf(count), Base64.NO_WRAP)
                    val message = JSONObject().put(
                        "realtimeInput",
                        JSONObject().put(
                            "mediaChunks",
                            JSONArray().put(
                                JSONObject()
                                    .put("mimeType", "audio/pcm;rate=$INPUT_RATE")
                                    .put("data", audio)
                            )
                        )
                    )
                    if (webSocket?.send(message.toString()) != true) {
                        failAndStop("Audio Gemini Live ko send nahi ho saka.")
                        break
                    }
                } else if (count < 0 && running.get()) {
                    failAndStop("Microphone se audio read nahi ho saka.")
                    break
                }
            }
        }, "GeminiLiveAudioInput").apply { start() }
    }

    private fun stopCall() {
        if (!running.getAndSet(false)) return
        handler.removeCallbacks(setupTimeout)
        webSocket?.close(1000, "Call ended by user")
        webSocket = null
        audioQueue.clear()
        try {
            audioRecord?.stop()
        } catch (_: IllegalStateException) {
        }
        try {
            audioTrack?.pause()
            audioTrack?.flush()
        } catch (_: IllegalStateException) {
        }
        echoCanceler?.release()
        echoCanceler = null
        audioRecord?.release()
        audioRecord = null
        audioTrack?.release()
        audioTrack = null
        inputThread?.interrupt()
        outputThread?.interrupt()
        inputThread = null
        outputThread = null
        client.dispatcher.cancelAll()
        _callStatus.value = GeminiLiveCallStatus()
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun failAndStop(message: String) {
        handler.removeCallbacks(setupTimeout)
        if (running.getAndSet(false)) {
            webSocket?.cancel()
            webSocket = null
            audioQueue.clear()
            try {
                audioRecord?.stop()
            } catch (_: IllegalStateException) {
            }
            audioRecord?.release()
            audioRecord = null
            try {
                audioTrack?.pause()
                audioTrack?.flush()
            } catch (_: IllegalStateException) {
            }
            audioTrack?.release()
            audioTrack = null
            echoCanceler?.release()
            echoCanceler = null
            inputThread?.interrupt()
            outputThread?.interrupt()
            inputThread = null
            outputThread = null
            _callStatus.value = GeminiLiveCallStatus(GeminiLiveCallStatus.Phase.FAILED, message)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            _callStatus.value = GeminiLiveCallStatus(GeminiLiveCallStatus.Phase.FAILED, message)
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Gemini Live Call",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, GeminiLiveCallService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Zain Gemini Live")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .addAction(0, "End call", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopCall()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
