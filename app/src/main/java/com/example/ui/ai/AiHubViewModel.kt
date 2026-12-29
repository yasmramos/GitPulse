package com.example.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.ai.ChatMessage
import com.example.data.ai.ChatRole
import com.example.data.ai.FirebaseAiRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiChatUiState(
  val messages: List<ChatMessage> = emptyList(),
  val isWaitingFirstToken: Boolean = false,
  val streamingText: String = "",
  val isGenerating: Boolean = false
)

class AiHubViewModel(
  private val aiRepository: AiRepository = FirebaseAiRepository()
) : ViewModel() {

  private val _chatState = MutableStateFlow(AiChatUiState())
  val chatState: StateFlow<AiChatUiState> = _chatState.asStateFlow()

  private var activeJob: Job? = null

  fun sendMessage(rawText: String) {
    val clean = rawText.trim()
    if (clean.isEmpty() || _chatState.value.isGenerating) return

    val historyBefore = _chatState.value.messages
    val userMessage = ChatMessage(
      id = UUID.randomUUID().toString(),
      role = ChatRole.USER,
      text = clean
    )

    _chatState.update {
      it.copy(
        messages = it.messages + userMessage,
        isWaitingFirstToken = true,
        streamingText = "",
        isGenerating = true
      )
    }

    launchChatTurn(history = historyBefore, prompt = clean)
  }

  fun retryLastTurn() {
    val current = _chatState.value
    if (current.isGenerating) return
    val lastMessage = current.messages.lastOrNull() ?: return
    if (!lastMessage.isError) return

    val withoutError = current.messages.dropLast(1)
    val lastUserMsg = withoutError.lastOrNull { it.role == ChatRole.USER } ?: return
    val historyBeforeUser = withoutError.dropLast(1)

    _chatState.update {
      it.copy(
        messages = withoutError,
        isWaitingFirstToken = true,
        streamingText = "",
        isGenerating = true
      )
    }

    launchChatTurn(history = historyBeforeUser, prompt = lastUserMsg.text)
  }

  fun stopGeneration() {
    if (!_chatState.value.isGenerating) return
    activeJob?.cancel()
    val partial = _chatState.value.streamingText.trim()
    _chatState.update { state ->
      val updated = if (partial.isNotEmpty()) {
        state.messages + ChatMessage(
          id = UUID.randomUUID().toString(),
          role = ChatRole.MODEL,
          text = partial
        )
      } else {
        state.messages
      }
      state.copy(
        messages = updated,
        isWaitingFirstToken = false,
        streamingText = "",
        isGenerating = false
      )
    }
  }

  fun clearChat() {
    activeJob?.cancel()
    _chatState.value = AiChatUiState()
  }

  private fun launchChatTurn(history: List<ChatMessage>, prompt: String) {
    activeJob?.cancel()
    activeJob = viewModelScope.launch {
      try {
        aiRepository.sendChatMessageStream(history = history, userMessage = prompt).collect { event ->
          when (event) {
            AiUiState.Idle -> Unit
            AiUiState.Loading -> {
              _chatState.update { it.copy(isWaitingFirstToken = true, streamingText = "") }
            }
            is AiUiState.Streaming -> {
              _chatState.update {
                it.copy(isWaitingFirstToken = false, streamingText = event.text)
              }
            }
            is AiUiState.Success -> {
              _chatState.update { state ->
                state.copy(
                  messages = state.messages + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = ChatRole.MODEL,
                    text = event.text
                  ),
                  isWaitingFirstToken = false,
                  streamingText = "",
                  isGenerating = false
                )
              }
            }
            is AiUiState.Error -> {
              _chatState.update { state ->
                state.copy(
                  messages = state.messages + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = ChatRole.MODEL,
                    text = event.message,
                    isError = true
                  ),
                  isWaitingFirstToken = false,
                  streamingText = "",
                  isGenerating = false
                )
              }
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      }
    }
  }
}
