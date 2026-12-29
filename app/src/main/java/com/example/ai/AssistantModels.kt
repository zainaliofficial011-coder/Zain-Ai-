package com.example.ai

data class AssistantAction(
    val type: String,
    val target: String = "",
    val message: String = "",
    val reply: String = "",
    val fromAi: Boolean = false
)

data class ChatTurn(
    val id: Long,
    val userText: String,
    val assistantReply: String,
    val actionType: String = "REPLY",
    val isSilent: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class MaleVoiceProfile(
    val id: String,
    val label: String,
    val tone: String
)

enum class OrbVisualState {
    IDLE,
    LISTENING_TALK,
    LISTENING_SILENT,
    THINKING,
    SPEAKING
}

enum class AiModelPreference(val modelId: String, val label: String, val description: String) {
    AUTO_FREE(
        modelId = "gemini-4-hydrogen",
        label = "Hydrogen + Lite Fallback",
        description = "Smart free model with automatic fast failover"
    ),
    FAST_LITE(
        modelId = "gemini-3.5-flash-lite",
        label = "Flash Lite (Fastest)",
        description = "Ultra-low latency free model for instant actions"
    )
}

object VoiceProfiles {
    val maleVoices = listOf(
        MaleVoiceProfile("Charon", "Charon", "Deep & confident male voice (Default)"),
        MaleVoiceProfile("Fenrir", "Fenrir", "Bold, energetic male tone"),
        MaleVoiceProfile("Orus", "Orus", "Calm & firm male tone"),
        MaleVoiceProfile("Puck", "Puck", "Friendly & lively male tone"),
        MaleVoiceProfile("Alnilam", "Alnilam", "Clear lower-mid male tone"),
        MaleVoiceProfile("Schedar", "Schedar", "Smooth & balanced male tone"),
        MaleVoiceProfile("Achird", "Achird", "Warm companion male tone")
    )
}

object AssistantPrefs {
    const val NAME = "zain_voice_prefs"
    const val KEY_USE_AI_VOICE = "use_ai_voice"
    const val KEY_MALE_VOICE = "ai_male_voice"
    const val KEY_MODEL_PREF = "ai_model_pref"
    const val KEY_ALWAYS_ON = "always_on_247"
    const val KEY_MEMORY_FACTS = "memory_facts_json"
    const val KEY_CHAT_HISTORY = "chat_history_json"
}
