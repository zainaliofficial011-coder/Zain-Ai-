package com.example.voice

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.ActionExecutor
import com.example.ai.AssistantMemoryStore
import com.example.ai.OrbVisualState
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
import kotlin.math.abs

/**
 * Floating Glowing AI Orb:
 * - Single Tap -> Talk & Act Mode (listens, executes action, replies in AI male voice)
 * - Long Press (550ms) -> Silent Action Mode (haptic + amber glow, executes action silently)
 * - Drag -> Smooth repositioning with automatic edge snap
 */
class OverlayOrbService : Service() {

    companion object {
        const val CHANNEL_ID = "zain_orb_channel"
        const val ACTION_STOP = "STOP_ORB"

        private val _isShowingFlow = MutableStateFlow(false)
        val isShowingFlow: StateFlow<Boolean> = _isShowingFlow.asStateFlow()

        private val _orbStateFlow = MutableStateFlow(OrbVisualState.IDLE)
        val orbStateFlow: StateFlow<OrbVisualState> = _orbStateFlow.asStateFlow()

        val isShowing: Boolean
            get() = _isShowingFlow.value
    }

    private lateinit var windowManager: WindowManager
    private var orbContainer: FrameLayout? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var parser: VoiceCommandParser
    private lateinit var executor: ActionExecutor
    private lateinit var voiceEngine: VoiceEngine

    private var silentMode = false

    override fun onCreate() {
        super.onCreate()
        _isShowingFlow.value = true
        _orbStateFlow.value = OrbVisualState.IDLE
        AssistantMemoryStore.ensureLoaded(this)
        parser = VoiceCommandParser(this)
        executor = ActionExecutor(this)
        voiceEngine = VoiceEngine(this)

        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            val special = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val mic = if (granted) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
            try {
                startForeground(1002, buildNotification(), special or mic)
            } catch (_: Exception) {
                startForeground(1002, buildNotification(), special)
            }
        } else {
            startForeground(1002, buildNotification())
        }
        setupOrbView()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun setupOrbView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val sizePx = (66 * density).toInt()
        val slop = ViewConfiguration.get(this).scaledTouchSlop

        val orb = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.orb_glow_idle)
            elevation = 20f
            contentDescription = "Zain floating AI voice orb"
        }

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx, sizePx,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - (14 * density).toInt()
            y = (resources.displayMetrics.heightPixels * 0.35f).toInt()
        }

        setOrbPulse(orb, 1.0f, 1.08f, 2200L)

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var longPressFired = false

        val longPressRunnable = Runnable {
            if (!moved) {
                longPressFired = true
                vibrateShort(70L)
                Toast.makeText(this, "Silent Mode — Sirf kaam karega", Toast.LENGTH_SHORT).show()
                startListening(orb, isSilent = true)
            }
        }

        orb.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    longPressFired = false
                    mainHandler.postDelayed(longPressRunnable, 550L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (moved) {
                        params.x = initialX + dx.toInt()
                        params.y = initialY + dy.toInt()
                        safeUpdateLayout(orb, params)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!moved && !longPressFired) {
                        view.performClick()
                        if (voiceEngine.isSpeaking) {
                            voiceEngine.stop()
                            setOrbIdle(orb)
                        } else {
                            vibrateShort(25L)
                            startListening(orb, isSilent = false)
                        }
                    } else if (moved) {
                        snapToNearestEdge(orb, params, sizePx)
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    true
                }

                else -> false
            }
        }

        orbContainer = orb
        orbParams = params
        try {
            windowManager.addView(orb, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun startListening(orb: View, isSilent: Boolean) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Pehle Microphone permission allow karein", Toast.LENGTH_SHORT).show()
            return
        }
        silentMode = isSilent
        voiceEngine.stop()

        _orbStateFlow.value = if (isSilent) OrbVisualState.LISTENING_SILENT else OrbVisualState.LISTENING_TALK
        orb.setBackgroundResource(if (isSilent) R.drawable.orb_glow_silent else R.drawable.orb_glow_listening)
        setOrbPulse(orb, 0.96f, 1.18f, 650L)

        speechRecognizer?.destroy()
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
                    setOrbIdle(orb)
                }

                override fun onResults(results: Bundle?) {
                    val heard = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (heard.isNotEmpty()) {
                        executeOrbCommand(orb, heard, silentMode)
                    } else {
                        setOrbIdle(orb)
                    }
                }
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-PK")
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            setOrbIdle(orb)
        }
    }

    private fun executeOrbCommand(orb: View, command: String, isSilent: Boolean) {
        _orbStateFlow.value = OrbVisualState.THINKING
        serviceScope.launch {
            val (actionType, reply) = withContext(Dispatchers.IO) {
                val local = parser.parseLocal(command)
                if (local != null) {
                    local.type to executor.execute(local)
                } else {
                    val screen = AssistantAccessibilityService.instance?.getScreenSummary().orEmpty()
                    val aiResult = parser.parseWithAi(
                        command = command,
                        screenContext = screen,
                        factsSummary = AssistantMemoryStore.getFactsSummary(this@OverlayOrbService),
                        chatHistory = AssistantMemoryStore.getHistoryForPrompt(this@OverlayOrbService)
                    )
                    aiResult.fold(
                        onSuccess = { act -> act.type to executor.execute(act) },
                        onFailure = { err -> "ERROR" to (err.localizedMessage ?: "AI error.") }
                    )
                }
            }

            AssistantMemoryStore.addChatTurn(
                context = this@OverlayOrbService,
                userText = command,
                assistantReply = reply,
                actionType = actionType,
                isSilent = isSilent
            )

            if (isSilent) {
                setOrbIdle(orb)
                vibrateShort(35L)
                Toast.makeText(this@OverlayOrbService, reply, Toast.LENGTH_SHORT).show()
            } else {
                _orbStateFlow.value = OrbVisualState.SPEAKING
                orb.setBackgroundResource(R.drawable.orb_glow_speaking)
                setOrbPulse(orb, 1.0f, 1.15f, 800L)
                voiceEngine.speak(
                    text = reply,
                    onStart = {
                        _orbStateFlow.value = OrbVisualState.SPEAKING
                        orb.setBackgroundResource(R.drawable.orb_glow_speaking)
                    },
                    onDone = { setOrbIdle(orb) }
                )
            }
        }
    }

    private fun setOrbIdle(orb: View) {
        _orbStateFlow.value = OrbVisualState.IDLE
        orb.setBackgroundResource(R.drawable.orb_glow_idle)
        setOrbPulse(orb, 1.0f, 1.08f, 2200L)
    }

    private fun setOrbPulse(orb: View, from: Float, to: Float, durationMs: Long) {
        pulseAnimator?.cancel()
        val scaleX = PropertyValuesHolder.ofFloat(View.SCALE_X, from, to, from)
        val scaleY = PropertyValuesHolder.ofFloat(View.SCALE_Y, from, to, from)
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(orb, scaleX, scaleY).apply {
            duration = durationMs
            repeatCount = ObjectAnimator.INFINITE
            start()
        }
    }

    private fun snapToNearestEdge(orb: View, params: WindowManager.LayoutParams, sizePx: Int) {
        val screenW = resources.displayMetrics.widthPixels
        val margin = (10 * resources.displayMetrics.density).toInt()
        val targetX = if (params.x + sizePx / 2 < screenW / 2) margin else screenW - sizePx - margin
        val startX = params.x
        ValueAnimator.ofInt(startX, targetX).apply {
            duration = 180L
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                safeUpdateLayout(orb, params)
            }
            start()
        }
    }

    private fun safeUpdateLayout(orb: View, params: WindowManager.LayoutParams) {
        if (!orb.isAttachedToWindow) return
        try {
            windowManager.updateViewLayout(orb, params)
        } catch (_: Exception) {
        }
    }

    private fun vibrateShort(ms: Long) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.orb_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayOrbService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.orb_notif_title))
            .setContentText(getString(R.string.orb_notif_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        _isShowingFlow.value = false
        _orbStateFlow.value = OrbVisualState.IDLE
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        pulseAnimator?.cancel()
        speechRecognizer?.destroy()
        voiceEngine.shutdown()
        orbContainer?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        orbContainer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
