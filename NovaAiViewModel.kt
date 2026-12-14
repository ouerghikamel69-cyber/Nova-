package com.nova.superapp.feature.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.superapp.data.network.NovaApiClient
import com.nova.superapp.data.network.NovaChatTurn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AiUiState(
    val isLoading: Boolean = false,
    val messages: List<NovaChatTurn> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class NovaAiViewModel @Inject constructor(
    private val apiClient: NovaApiClient
) : ViewModel() {
    private val _uiState = MutableStateFlow(AiUiState())
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    fun submitPrompt(prompt: String, mode: String = "general") {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _uiState.value.isLoading) return

        val previousMessages = _uiState.value.messages.takeLast(12)
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            messages = _uiState.value.messages + NovaChatTurn("user", cleanPrompt),
            errorMessage = null
        )

        viewModelScope.launch {
            apiClient.askAiAssistant(cleanPrompt, mode, previousMessages)
                .onSuccess { reply ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        messages = _uiState.value.messages + NovaChatTurn("model", reply),
                        errorMessage = null
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "NOVA could not reply. Please try again."
                    )
                }
        }
    }

    fun clearConversation() {
        if (!_uiState.value.isLoading) _uiState.value = AiUiState()
    }
}
