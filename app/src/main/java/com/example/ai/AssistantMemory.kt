package com.example.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared local memory store (facts + recent conversation turns) backed by SharedPreferences.
 * Broadcasts live updates via StateFlows so the Compose UI reflects Floating Orb & 24/7 actions immediately.
 */
object AssistantMemoryStore {

    private val _facts = MutableStateFlow<List<String>>(emptyList())
    val facts: StateFlow<List<String>> = _facts.asStateFlow()

    private val _history = MutableStateFlow<List<ChatTurn>>(emptyList())
    val history: StateFlow<List<ChatTurn>> = _history.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(
                AssistantPrefs.NAME,
                Context.MODE_PRIVATE
            )
            _facts.value = readFacts(prefs.getString(AssistantPrefs.KEY_MEMORY_FACTS, "[]").orEmpty())
            _history.value = readHistory(prefs.getString(AssistantPrefs.KEY_CHAT_HISTORY, "[]").orEmpty())
            initialized = true
        }
    }

    fun saveFact(context: Context, fact: String) {
        val clean = fact.trim()
        if (clean.isEmpty()) return
        ensureLoaded(context)
        val updated = (_facts.value.filterNot { it.equals(clean, ignoreCase = true) } + clean).takeLast(40)
        _facts.value = updated
        val array = JSONArray()
        updated.forEach { array.put(it) }
        context.applicationContext.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(AssistantPrefs.KEY_MEMORY_FACTS, array.toString())
            .apply()
    }

    fun removeFact(context: Context, fact: String) {
        ensureLoaded(context)
        val updated = _facts.value.filterNot { it == fact }
        _facts.value = updated
        val array = JSONArray()
        updated.forEach { array.put(it) }
        context.applicationContext.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(AssistantPrefs.KEY_MEMORY_FACTS, array.toString())
            .apply()
    }

    fun addChatTurn(
        context: Context,
        userText: String,
        assistantReply: String,
        actionType: String = "REPLY",
        isSilent: Boolean = false
    ) {
        ensureLoaded(context)
        val turn = ChatTurn(
            id = System.currentTimeMillis(),
            userText = userText.trim(),
            assistantReply = assistantReply.trim(),
            actionType = actionType,
            isSilent = isSilent
        )
        val updated = (_history.value + turn).takeLast(30)
        _history.value = updated
        val array = JSONArray()
        updated.forEach { t ->
            array.put(
                JSONObject()
                    .put("id", t.id)
                    .put("userText", t.userText)
                    .put("assistantReply", t.assistantReply)
                    .put("actionType", t.actionType)
                    .put("isSilent", t.isSilent)
                    .put("timestampMs", t.timestampMs)
            )
        }
        context.applicationContext.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(AssistantPrefs.KEY_CHAT_HISTORY, array.toString())
            .apply()
    }

    fun clearAll(context: Context) {
        ensureLoaded(context)
        _facts.value = emptyList()
        _history.value = emptyList()
        context.applicationContext.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(AssistantPrefs.KEY_MEMORY_FACTS, "[]")
            .putString(AssistantPrefs.KEY_CHAT_HISTORY, "[]")
            .apply()
    }

    fun getFactsSummary(context: Context): String {
        ensureLoaded(context)
        val list = _facts.value
        return if (list.isEmpty()) "Abhi kuch save nahi hai." else list.joinToString("\n") { "• $it" }
    }

    fun getHistoryForPrompt(context: Context): String {
        ensureLoaded(context)
        return _history.value.takeLast(6).joinToString("\n") {
            "User: ${it.userText}\nZain: ${it.assistantReply}"
        }
    }

    private fun readFacts(raw: String): List<String> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    } catch (_: Exception) {
        emptyList()
    }

    private fun readHistory(raw: String): List<ChatTurn> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            ChatTurn(
                id = obj.optLong("id", idx.toLong()),
                userText = obj.optString("userText", ""),
                assistantReply = obj.optString("assistantReply", ""),
                actionType = obj.optString("actionType", "REPLY"),
                isSilent = obj.optBoolean("isSilent", false),
                timestampMs = obj.optLong("timestampMs", 0L)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
