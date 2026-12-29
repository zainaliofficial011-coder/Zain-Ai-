package com.example.ui

import android.Manifest
import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ActionExecutor
import com.example.ai.AiProvider
import com.example.ai.AssistantMemoryStore
import com.example.ai.AssistantPrefs
import com.example.ai.ChatTurn
import com.example.ai.OrbVisualState
import com.example.ai.VoiceCommandParser
import com.example.ai.VoiceEngine
import com.example.ai.VoiceProfiles
import com.example.voice.AssistantAccessibilityService
import com.example.voice.AssistantDeviceAdminReceiver
import com.example.voice.AssistantForegroundService
import com.example.voice.GeminiLiveCallService
import com.example.voice.GeminiLiveCallStatus
import com.example.voice.OverlayOrbService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ZainTab {
    ORB, CHAT, CONTROLS, VOICE
}

data class SystemStatus(
    val micGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val adminActive: Boolean = false,
    val orbShowing: Boolean = false,
    val alwaysOnRunning: Boolean = false
)

data class ZainUiState(
    val selectedTab: ZainTab = ZainTab.ORB,
    val orbState: OrbVisualState = OrbVisualState.IDLE,
    val lastCommand: String = "",
    val lastReply: String = "Assalam o Alaikum dost! Main Zain hoon. Tap karke baat karo ya hold karke silent kaam karwao.",
    val lastActionType: String = "READY",
    val lastError: String? = null,
    val setupNotice: String? = null,
    val lastUsedAiVoice: Boolean? = null,
    val isSilentModeActive: Boolean = false,
    val provider: AiProvider = AiProvider.GOOGLE_AI_STUDIO,
    val apiKey: String = "",
    val baseUrl: String = AiProvider.GOOGLE_AI_STUDIO.defaultBaseUrl,
    val model: String = AiProvider.GOOGLE_AI_STUDIO.defaultModel,
    val ttsModel: String = VoiceProfiles.DEFAULT_TTS_MODEL,
    val setupDone: Boolean = false,
    val isTestingConnection: Boolean = false,
    val useAiVoice: Boolean = true,
    val selectedMaleVoice: String = "Charon",
    val liveCallStatus: GeminiLiveCallStatus = GeminiLiveCallStatus(),
    val status: SystemStatus = SystemStatus(),
    val facts: List<String> = emptyList(),
    val history: List<ChatTurn> = emptyList()
)

class ZainViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val prefs = context.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
    private val parser by lazy { VoiceCommandParser(context) }
    private val executor by lazy { ActionExecutor(context) }
    private val voiceEngine by lazy { VoiceEngine(context) }

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<ZainUiState> = _uiState.asStateFlow()

    init {
        AssistantMemoryStore.ensureLoaded(context)
        observeLiveFlows()
        refreshSystemStatus()
    }

    private fun loadInitialState(): ZainUiState {
        val providerName = prefs.getString(AssistantPrefs.KEY_PROVIDER, AiProvider.GOOGLE_AI_STUDIO.name)
        val provider = AiProvider.entries.firstOrNull { it.name == providerName }
            ?: AiProvider.GOOGLE_AI_STUDIO
        val apiKey = prefs.getString(AssistantPrefs.KEY_API_KEY, "").orEmpty()
        val baseUrl = prefs.getString(AssistantPrefs.KEY_BASE_URL, provider.defaultBaseUrl)
            .orEmpty().ifBlank { provider.defaultBaseUrl }
        val model = prefs.getString(AssistantPrefs.KEY_MODEL, provider.defaultModel)
            .orEmpty().ifBlank { provider.defaultModel }
        val ttsModel = prefs.getString(AssistantPrefs.KEY_TTS_MODEL, VoiceProfiles.DEFAULT_TTS_MODEL)
            .orEmpty().ifBlank { VoiceProfiles.DEFAULT_TTS_MODEL }

        return ZainUiState(
            provider = provider,
            apiKey = apiKey,
            baseUrl = baseUrl,
            model = model,
            ttsModel = ttsModel,
            setupDone = prefs.getBoolean(AssistantPrefs.KEY_SETUP_DONE, apiKey.isNotBlank()),
            useAiVoice = prefs.getBoolean(AssistantPrefs.KEY_USE_AI_VOICE, true),
            selectedMaleVoice = prefs.getString(AssistantPrefs.KEY_MALE_VOICE, "Charon")
                .orEmpty().ifEmpty { "Charon" }
        )
    }

    private fun observeLiveFlows() {
        viewModelScope.launch {
            GeminiLiveCallService.callStatus.collect { callStatus ->
                _uiState.update { it.copy(liveCallStatus = callStatus) }
            }
        }
        viewModelScope.launch {
            combine(
                AssistantMemoryStore.facts,
                AssistantMemoryStore.history,
                OverlayOrbService.isShowingFlow,
                AssistantForegroundService.isRunningFlow,
                OverlayOrbService.orbStateFlow
            ) { facts, history, orbShowing, alwaysOnRunning, overlayOrbState ->
                FiveTuple(facts, history, orbShowing, alwaysOnRunning, overlayOrbState)
            }.collect { (facts, history, orbShowing, alwaysOnRunning, overlayOrbState) ->
                _uiState.update { state ->
                    val mergedOrbState = if (orbShowing && overlayOrbState != OrbVisualState.IDLE) {
                        overlayOrbState
                    } else {
                        state.orbState
                    }
                    state.copy(
                        facts = facts,
                        history = history,
                        orbState = mergedOrbState,
                        status = state.status.copy(
                            orbShowing = orbShowing,
                            alwaysOnRunning = alwaysOnRunning
                        )
                    )
                }
            }
        }
    }

    private data class FiveTuple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    fun refreshSystemStatus() {
        val mic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val overlay = Settings.canDrawOverlays(context)
        val acc = AssistantAccessibilityService.isEnabled()
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = dpm.isAdminActive(ComponentName(context, AssistantDeviceAdminReceiver::class.java))
        _uiState.update {
            it.copy(
                status = it.status.copy(
                    micGranted = mic,
                    overlayGranted = overlay,
                    accessibilityEnabled = acc,
                    adminActive = admin,
                    orbShowing = OverlayOrbService.isShowing,
                    alwaysOnRunning = AssistantForegroundService.isRunning
                )
            )
        }
    }

    fun selectTab(tab: ZainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setSilentMode(silent: Boolean) {
        _uiState.update {
            it.copy(
                isSilentModeActive = silent,
                orbState = if (silent) OrbVisualState.LISTENING_SILENT else OrbVisualState.LISTENING_TALK
            )
        }
    }

    fun resetOrbIdle() {
        _uiState.update { it.copy(orbState = OrbVisualState.IDLE) }
    }

    fun selectProviderPreset(provider: AiProvider) {
        prefs.edit()
            .putString(AssistantPrefs.KEY_PROVIDER, provider.name)
            .putString(AssistantPrefs.KEY_BASE_URL, provider.defaultBaseUrl)
            .putString(AssistantPrefs.KEY_MODEL, provider.defaultModel)
            .apply()
        _uiState.update {
            it.copy(
                provider = provider,
                baseUrl = provider.defaultBaseUrl,
                model = provider.defaultModel,
                setupNotice = null
            )
        }
    }

    fun saveAiConfiguration(
        provider: AiProvider,
        apiKey: String,
        baseUrl: String,
        model: String,
        ttsModel: String = _uiState.value.ttsModel
    ) {
        val cleanKey = apiKey.trim()
        val cleanUrl = baseUrl.trim().trimEnd('/').ifEmpty { provider.defaultBaseUrl }
        val cleanModel = model.trim().ifEmpty { provider.defaultModel }
        val cleanTts = ttsModel.trim().ifEmpty { VoiceProfiles.DEFAULT_TTS_MODEL }

        prefs.edit()
            .putString(AssistantPrefs.KEY_PROVIDER, provider.name)
            .putString(AssistantPrefs.KEY_API_KEY, cleanKey)
            .putString(AssistantPrefs.KEY_BASE_URL, cleanUrl)
            .putString(AssistantPrefs.KEY_MODEL, cleanModel)
            .putString(AssistantPrefs.KEY_TTS_MODEL, cleanTts)
            .putBoolean(AssistantPrefs.KEY_SETUP_DONE, true)
            .apply()

        _uiState.update {
            it.copy(
                provider = provider,
                apiKey = cleanKey,
                baseUrl = cleanUrl,
                model = cleanModel,
                ttsModel = cleanTts,
                setupDone = true,
                lastError = null,
                setupNotice = if (cleanKey.isNotEmpty()) {
                    "${provider.title} setup save ho gaya!"
                } else {
                    "Offline mode saved (API key khali hai)."
                }
            )
        }
    }

    fun skipInitialSetup() {
        prefs.edit().putBoolean(AssistantPrefs.KEY_SETUP_DONE, true).apply()
        _uiState.update { it.copy(setupDone = true) }
    }

    fun testAiConnection() {
        if (_uiState.value.apiKey.isBlank()) {
            _uiState.update { it.copy(setupNotice = "Pehle API key paste aur Save karein.") }
            return
        }
        _uiState.update { it.copy(isTestingConnection = true, setupNotice = "AI connection check ho raha hai...") }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                parser.parseWithAi(
                    command = "Salam Zain, sirf 1 chhota jumla bolo test ke liye.",
                    screenContext = "",
                    factsSummary = "",
                    chatHistory = ""
                )
            }
            res.fold(
                onSuccess = { act ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            setupNotice = "Connected! Reply: ${act.reply}"
                        )
                    }
                    voiceEngine.speak(act.reply)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            setupNotice = err.localizedMessage ?: "Connection fail hua."
                        )
                    }
                }
            )
        }
    }

    fun setUseAiVoice(enabled: Boolean) {
        prefs.edit().putBoolean(AssistantPrefs.KEY_USE_AI_VOICE, enabled).apply()
        _uiState.update { it.copy(useAiVoice = enabled) }
    }

    fun selectMaleVoice(voiceId: String) {
        prefs.edit().putString(AssistantPrefs.KEY_MALE_VOICE, voiceId).apply()
        _uiState.update { it.copy(selectedMaleVoice = voiceId) }
    }

    fun dismissError() {
        _uiState.update { it.copy(lastError = null) }
    }

    fun saveMemoryFact(fact: String) {
        if (fact.isBlank()) return
        AssistantMemoryStore.saveFact(context, fact)
    }

    fun removeMemoryFact(fact: String) {
        AssistantMemoryStore.removeFact(context, fact)
    }

    fun clearAllMemory() {
        AssistantMemoryStore.clearAll(context)
        _uiState.update {
            it.copy(
                lastReply = "Saari saved memory clear kar di hai dost.",
                lastActionType = "CLEAR_MEMORY"
            )
        }
    }

    fun testMaleVoice() {
        val voice = _uiState.value.selectedMaleVoice
        val sample = "Assalam o Alaikum dost! Main Zain hoon, $voice voice mein bol raha hoon. Hukum karein, kya kaam hai?"
        _uiState.update {
            it.copy(
                lastReply = sample,
                lastActionType = "VOICE_TEST",
                orbState = OrbVisualState.SPEAKING
            )
        }
        voiceEngine.speak(
            text = sample,
            onStart = { usedAi ->
                _uiState.update {
                    it.copy(
                        lastUsedAiVoice = usedAi,
                        orbState = OrbVisualState.SPEAKING
                    )
                }
            },
            onDone = {
                _uiState.update { it.copy(orbState = OrbVisualState.IDLE) }
            }
        )
    }

    fun stopVoice() {
        voiceEngine.stop()
        _uiState.update { it.copy(orbState = OrbVisualState.IDLE) }
    }

    fun handleCommand(rawText: String, silent: Boolean = false) {
        val command = rawText.trim()
        if (command.isEmpty()) return

        voiceEngine.stop()
        _uiState.update {
            it.copy(
                lastCommand = command,
                lastReply = if (silent) "Silent action chala raha hoon..." else "Soch raha hoon dost...",
                lastError = null,
                isSilentModeActive = silent,
                orbState = OrbVisualState.THINKING
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val local = parser.parseLocal(command)
                if (local != null) {
                    Triple(local.type, executor.execute(local), null as String?)
                } else {
                    val screen = AssistantAccessibilityService.instance?.getScreenSummary().orEmpty()
                    val aiResult = parser.parseWithAi(
                        command = command,
                        screenContext = screen,
                        factsSummary = AssistantMemoryStore.getFactsSummary(context),
                        chatHistory = AssistantMemoryStore.getHistoryForPrompt(context)
                    )
                    aiResult.fold(
                        onSuccess = { action ->
                            Triple(action.type, executor.execute(action), null)
                        },
                        onFailure = { err ->
                            val msg = err.localizedMessage ?: "AI se rabta nahi ho saka."
                            Triple("ERROR", msg, msg)
                        }
                    )
                }
            }

            val (actionType, reply, errorMsg) = result
            AssistantMemoryStore.addChatTurn(
                context = context,
                userText = command,
                assistantReply = reply,
                actionType = actionType,
                isSilent = silent
            )
            refreshSystemStatus()

            _uiState.update {
                it.copy(
                    lastActionType = actionType,
                    lastReply = reply,
                    lastError = errorMsg,
                    orbState = if (silent || errorMsg != null) OrbVisualState.IDLE else OrbVisualState.SPEAKING
                )
            }

            if (!silent && errorMsg == null) {
                voiceEngine.speak(
                    text = reply,
                    onStart = { usedAi ->
                        _uiState.update {
                            it.copy(
                                lastUsedAiVoice = usedAi,
                                orbState = OrbVisualState.SPEAKING
                            )
                        }
                    },
                    onDone = {
                        _uiState.update { it.copy(orbState = OrbVisualState.IDLE) }
                    }
                )
            }
        }
    }

    override fun onCleared() {
        voiceEngine.shutdown()
        super.onCleared()
    }
}
