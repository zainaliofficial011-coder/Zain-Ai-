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
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.ActionExecutor
import com.example.ai.AssistantMemoryStore
import com.example.ai.AssistantPrefs
import com.example.ai.VoiceCommandParser
import com.example.ai.VoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AssistantForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "zain_247_channel"
        const val NOTIF_ID = 1001
        const val ACTION_STOP = "STOP_SERVICE"

        private val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        val isRunning: Boolean
            get() = _isRunningFlow.value
    }

    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val restartRunnable = Runnable { startListeningOnce() }
    private val wakeRegex = Regex("\\b(hey zain|ok zain|suno zain|zain|hey zen)\\b", RegexOption.IGNORE_CASE)

    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var parser: VoiceCommandParser
    private lateinit var executor: ActionExecutor
    private lateinit var voiceEngine: VoiceEngine

    override fun onCreate() {
        super.onCreate()
        _isRunningFlow.value = true
        AssistantMemoryStore.ensureLoaded(this)
        parser = VoiceCommandParser(this)
        executor = ActionExecutor(this)
        voiceEngine = VoiceEngine(this)
        createNotificationChannel()

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _isRunningFlow.value = false
            stopSelf()
            return
        }

        val notif = buildNotification(getString(R.string.always_on_notif_text))
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } catch (_: Exception) {
                _isRunningFlow.value = false
                stopSelf()
                return
            }
        } else {
            startForeground(NOTIF_ID, notif)
        }
        initContinuousListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            getSharedPreferences(AssistantPrefs.NAME, MODE_PRIVATE)
                .edit()
                .putBoolean(AssistantPrefs.KEY_ALWAYS_ON, false)
                .apply()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun initContinuousListener() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    scheduleRestart(1600)
                }

                override fun onResults(results: Bundle?) {
                    val heard = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()

                    if (heard.isNotEmpty()) {
                        processWakeOrCommand(heard)
                    }
                    scheduleRestart(1000)
                }
            })
        }
        startListeningOnce()
    }

    private fun processWakeOrCommand(heard: String) {
        if (!wakeRegex.containsMatchIn(heard)) return

        val cleanedCommand = heard.replace(wakeRegex, " ").replace(Regex("\\s+"), " ").trim()
        if (cleanedCommand.isEmpty()) {
            wakeScreenBriefly()
            voiceEngine.speak("Ji dost, main Zain hoon! Hukum karein.")
            return
        }

        serviceScope.launch {
            val (actionType, reply) = withContext(Dispatchers.IO) {
                val local = parser.parseLocal(cleanedCommand)
                if (local != null) {
                    local.type to executor.execute(local)
                } else {
                    val screen = AssistantAccessibilityService.instance?.getScreenSummary().orEmpty()
                    val aiResult = parser.parseWithAi(
                        command = cleanedCommand,
                        screenContext = screen,
                        factsSummary = AssistantMemoryStore.getFactsSummary(this@AssistantForegroundService),
                        chatHistory = AssistantMemoryStore.getHistoryForPrompt(this@AssistantForegroundService)
                    )
                    aiResult.fold(
                        onSuccess = { act -> act.type to executor.execute(act) },
                        onFailure = { err -> "ERROR" to (err.localizedMessage ?: "AI error.") }
                    )
                }
            }
            AssistantMemoryStore.addChatTurn(
                context = this@AssistantForegroundService,
                userText = cleanedCommand,
                assistantReply = reply,
                actionType = actionType,
                isSilent = false
            )
            voiceEngine.speak(reply)
        }
    }

    private fun startListeningOnce() {
        if (!_isRunningFlow.value) return
        if (voiceEngine.isSpeaking) {
            scheduleRestart(1100)
            return
        }
        try {
            speechRecognizer?.cancel()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-PK")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            scheduleRestart(2500)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!_isRunningFlow.value) return
        handler.removeCallbacks(restartRunnable)
        handler.postDelayed(restartRunnable, delayMs)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.always_on_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, AssistantForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.always_on_notif_title))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun wakeScreenBriefly() {
        try {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "zain:wake_word_lock"
            )
            wl.acquire(4000)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        _isRunningFlow.value = false
        handler.removeCallbacks(restartRunnable)
        serviceScope.cancel()
        speechRecognizer?.destroy()
        voiceEngine.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
