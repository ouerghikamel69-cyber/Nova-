package com.nova.superapp.feature.ai

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.nova.superapp.data.network.NovaApiClient
import com.nova.superapp.data.network.NovaChatTurn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

data class AiUiState(
    val isLoading: Boolean = false,
    val messages: List<NovaChatTurn> = emptyList(),
    val history: List<List<NovaChatTurn>> = emptyList(),
    val errorMessage: String? = null,
    val canRetry: Boolean = false
)

@HiltViewModel
class NovaAiViewModel @Inject constructor(
    private val apiClient: NovaApiClient,
    @ApplicationContext appContext: Context
) : ViewModel() {
    private val preferences = appContext.getSharedPreferences("nova_ai_conversations", Context.MODE_PRIVATE)
    private val storageKey = "messages_" + (FirebaseAuth.getInstance().currentUser?.uid ?: "signed_out")
    private val historyKey = "history_" + (FirebaseAuth.getInstance().currentUser?.uid ?: "signed_out")
    private var retryPrompt: String? = null

    private val _uiState = MutableStateFlow(AiUiState(messages = loadMessages(), history = loadHistory()))
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private fun loadMessages(): List<NovaChatTurn> {
        return runCatching {
            val stored = preferences.getString(storageKey, null) ?: return emptyList()
            val array = JSONArray(stored)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val role = item.optString("role")
                    val text = item.optString("text")
                    if (role in listOf("user", "model") && text.isNotBlank()) {
                        add(NovaChatTurn(role, text))
                    }
                }
            }.takeLast(40)
        }.getOrDefault(emptyList())
    }

    private fun loadHistory(): List<List<NovaChatTurn>> = runCatching {
        val stored = preferences.getString(historyKey, null) ?: return emptyList()
        val array = JSONArray(stored)
        buildList {
            for (index in 0 until array.length()) {
                val conversation = array.optJSONArray(index) ?: continue
                val turns = buildList {
                    for (i in 0 until conversation.length()) {
                        val item = conversation.optJSONObject(i) ?: continue
                        val role = item.optString("role")
                        val text = item.optString("text")
                        if (role in listOf("user", "model") && text.isNotBlank()) add(NovaChatTurn(role, text))
                    }
                }
                if (turns.isNotEmpty()) add(turns)
            }
        }.takeLast(20).reversed()
    }.getOrDefault(emptyList())

    private fun saveHistory(history: List<List<NovaChatTurn>>) {
        val array = JSONArray()
        history.takeLast(20).forEach { conversation ->
            val turns = JSONArray()
            conversation.takeLast(40).forEach { turn ->
                turns.put(JSONObject().put("role", turn.role).put("text", turn.text))
            }
            array.put(turns)
        }
        preferences.edit().putString(historyKey, array.toString()).apply()
    }

    fun archiveAndStartNewChat() {
        if (_uiState.value.isLoading) return
        val current = _uiState.value.messages
        val updatedHistory = if (current.isNotEmpty()) (listOf(current) + _uiState.value.history).take(20) else _uiState.value.history
        saveHistory(updatedHistory)
        retryPrompt = null
        preferences.edit().remove(storageKey).apply()
        _uiState.value = AiUiState(history = updatedHistory)
    }

    fun restoreConversation(index: Int) {
        if (_uiState.value.isLoading) return
        val conversation = _uiState.value.history.getOrNull(index) ?: return
        retryPrompt = null
        saveMessages(conversation)
        _uiState.value = _uiState.value.copy(messages = conversation, errorMessage = null, canRetry = false)
    }

    fun deleteHistory() {
        preferences.edit().remove(historyKey).apply()
        _uiState.value = _uiState.value.copy(history = emptyList())
    }

    private fun saveMessages(messages: List<NovaChatTurn>) {
        val array = JSONArray()
        messages.takeLast(40).forEach { turn ->
            array.put(JSONObject().put("role", turn.role).put("text", turn.text))
        }
        preferences.edit().putString(storageKey, array.toString()).apply()
    }

    fun submitPrompt(prompt: String, mode: String = "general") {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _uiState.value.isLoading) return

        retryPrompt = null
        val updatedMessages = (_uiState.value.messages + NovaChatTurn("user", cleanPrompt)).takeLast(40)
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            messages = updatedMessages,
            errorMessage = null,
            canRetry = false
        )
        saveMessages(updatedMessages)

        viewModelScope.launch {
            apiClient.askAiAssistant(cleanPrompt, mode, updatedMessages.dropLast(1).takeLast(8))
                .onSuccess { reply ->
                    val completed = (_uiState.value.messages + NovaChatTurn("model", reply)).takeLast(40)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        messages = completed,
                        errorMessage = null,
                        canRetry = false
                    )
                    retryPrompt = null
                    saveMessages(completed)
                }
                .onFailure { error ->
                    retryPrompt = cleanPrompt
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "NOVA could not reply. Please try again.",
                        canRetry = true
                    )
                }
        }
    }

    fun retryLastPrompt() {
        val prompt = retryPrompt ?: return
        if (_uiState.value.isLoading) return
        val history = _uiState.value.messages.dropLast(1).takeLast(8)
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, canRetry = false)
        viewModelScope.launch {
            apiClient.askAiAssistant(prompt, "general", history)
                .onSuccess { reply ->
                    val completed = (_uiState.value.messages + NovaChatTurn("model", reply)).takeLast(40)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        messages = completed,
                        errorMessage = null,
                        canRetry = false
                    )
                    retryPrompt = null
                    saveMessages(completed)
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "NOVA could not reply. Please try again.",
                        canRetry = true
                    )
                }
        }
    }

    fun clearConversation() = archiveAndStartNewChat()
}
