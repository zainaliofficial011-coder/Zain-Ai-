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
import com.example.ai.AiModelPreference
import com.example.ai.AssistantMemoryStore
import com.example.ai.AssistantPrefs
import com.example.ai.ChatTurn
import com.example.ai.OrbVisualState
import com.example.ai.VoiceCommandParser
import com.example.ai.VoiceEngine
import com.example.voice.AssistantAccessibilityService
import com.example.voice.AssistantDeviceAdminReceiver
import com.example.voice.AssistantForegroundService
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
    val lastUsedAiVoice: Boolean? = null,
    val isSilentModeActive: Boolean = false,
    val useAiVoice: Boolean = true,
    val selectedMaleVoice: String = "Charon",
    val modelPreference: AiModelPreference = AiModelPreference.AUTO_FREE,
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
        val prefName = prefs.getString(AssistantPrefs.KEY_MODEL_PREF, AiModelPreference.AUTO_FREE.name)
        val modelPref = AiModelPreference.entries.firstOrNull { it.name == prefName }
            ?: AiModelPreference.AUTO_FREE
        return ZainUiState(
            useAiVoice = prefs.getBoolean(AssistantPrefs.KEY_USE_AI_VOICE, true),
            selectedMaleVoice = prefs.getString(AssistantPrefs.KEY_MALE_VOICE, "Charon")
                .orEmpty().ifEmpty { "Charon" },
            modelPreference = modelPref
        )
    }

    private fun observeLiveFlows() {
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

    fun setUseAiVoice(enabled: Boolean) {
        prefs.edit().putBoolean(AssistantPrefs.KEY_USE_AI_VOICE, enabled).apply()
        _uiState.update { it.copy(useAiVoice = enabled) }
    }

    fun selectMaleVoice(voiceId: String) {
        prefs.edit().putString(AssistantPrefs.KEY_MALE_VOICE, voiceId).apply()
        _uiState.update { it.copy(selectedMaleVoice = voiceId) }
    }

    fun selectModelPreference(pref: AiModelPreference) {
        prefs.edit().putString(AssistantPrefs.KEY_MODEL_PREF, pref.name).apply()
        _uiState.update { it.copy(modelPreference = pref) }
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
