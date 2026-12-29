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

enum class AiProvider(
    val title: String,
    val subtitle: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val keyHint: String,
    val suggestedModels: List<String>
) {
    GOOGLE_AI_STUDIO(
        title = "Google AI Studio",
        subtitle = "Default Gemini REST + Free Male AI Vocal (gemini-2.5-flash-preview-tts)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        keyHint = "AIza... (Google AI Studio API Key)",
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")
    ),
    GROQ(
        title = "Groq",
        subtitle = "Ultra-fast OpenAI-compatible AI + Free Offline Male Voice",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        keyHint = "gsk_... (Groq API Key)",
        suggestedModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "mixtral-8x7b-32768"
        )
    ),
    CUSTOM(
        title = "Custom URL",
        subtitle = "Any OpenAI-compatible Base URL (/chat/completions)",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        keyHint = "Bearer API Key",
        suggestedModels = emptyList()
    )
}

object VoiceProfiles {
    const val DEFAULT_TTS_MODEL = "gemini-2.5-flash-preview-tts"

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
    const val KEY_PROVIDER = "ai_provider"
    const val KEY_API_KEY = "ai_api_key"
    const val KEY_BASE_URL = "ai_base_url"
    const val KEY_MODEL = "ai_model_id"
    const val KEY_TTS_MODEL = "ai_tts_model_id"
    const val KEY_SETUP_DONE = "ai_setup_done"
    const val KEY_USE_AI_VOICE = "use_ai_voice"
    const val KEY_MALE_VOICE = "ai_male_voice"
    const val KEY_ALWAYS_ON = "always_on_247"
    const val KEY_MEMORY_FACTS = "memory_facts_json"
    const val KEY_CHAT_HISTORY = "chat_history_json"
}
