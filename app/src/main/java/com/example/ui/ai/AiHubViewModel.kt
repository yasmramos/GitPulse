package com.example.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.ai.ChatMessage
import com.example.data.ai.ChatRole
import com.example.data.ai.FirebaseAiRepository
import com.example.data.local.AiChatHistoryStore
import com.example.data.local.AiChatSession
import com.example.data.local.ReadmeCache
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiChatUiState(
  val currentSessionId: String = UUID.randomUUID().toString(),
  val messages: List<ChatMessage> = emptyList(),
  val isWaitingFirstToken: Boolean = false,
  val streamingText: String = "",
  val isGenerating: Boolean = false,
  val savedSessions: List<AiChatSession> = emptyList(),
  val attachedRepoName: String? = null,
  val attachedRepoContext: String? = null,
  val isLoadingRepoContext: Boolean = false,
  val repoAttachError: String? = null
)

class AiHubViewModel(
  private val aiRepository: AiRepository = FirebaseAiRepository()
) : ViewModel() {

  private val _chatState = MutableStateFlow(AiChatUiState())
  val chatState: StateFlow<AiChatUiState> = _chatState.asStateFlow()

  private var historyStore: AiChatHistoryStore? = null
  private var activeJob: Job? = null

  fun initStore(store: AiChatHistoryStore) {
    if (historyStore != null) return
    historyStore = store
    val loaded = store.loadSessions()
    _chatState.update { it.copy(savedSessions = loaded) }
  }

  private fun persistCurrentSession() {
    val store = historyStore ?: return
    val state = _chatState.value
    val nonErrorMessages = state.messages
    if (nonErrorMessages.isEmpty()) return

    val firstUserText = nonErrorMessages.firstOrNull { it.role == ChatRole.USER }?.text.orEmpty()
    val rawTitle = firstUserText.ifBlank { state.attachedRepoName ?: "Conversación" }
    val title = if (state.attachedRepoName != null && !rawTitle.contains(state.attachedRepoName)) {
      "${state.attachedRepoName.substringAfter('/')} · $rawTitle"
    } else {
      rawTitle
    }.take(52)

    val session = AiChatSession(
      id = state.currentSessionId,
      title = title,
      repoContextName = state.attachedRepoName,
      repoContextSummary = state.attachedRepoContext,
      messages = nonErrorMessages,
      updatedAt = System.currentTimeMillis()
    )
    val updatedSessions = store.saveSession(session)
    _chatState.update { it.copy(savedSessions = updatedSessions) }
  }

  fun attachRepoContext(
    owner: String,
    repoName: String,
    apiService: GitHubApiService,
    readmeCache: ReadmeCache,
    onSuccess: () -> Unit = {}
  ) {
    if (_chatState.value.isLoadingRepoContext) return
    _chatState.update { it.copy(isLoadingRepoContext = true, repoAttachError = null) }
    viewModelScope.launch {
      try {
        val repo = apiService.getRepository(owner, repoName)
        val readmeText = try {
          val readme = apiService.getReadme(owner, repoName, ref = repo.defaultBranch)
          val decoded = GitHubFormatters.decodeBase64Content(readme.content)
          if (decoded.isNotBlank()) readmeCache.save(owner, repoName, decoded)
          decoded
        } catch (_: Exception) {
          readmeCache.load(owner, repoName).orEmpty()
        }

        val contextBlock = buildString {
          append("Repositorio: ${repo.fullName}\n")
          repo.language?.let { append("Lenguaje principal: $it\n") }
          append("Estrellas: ${repo.stargazersCount} · Forks: ${repo.forksCount}\n")
          repo.defaultBranch?.let { append("Rama por defecto: $it\n") }
          if (!repo.description.isNullOrBlank()) {
            append("Descripción: ${repo.description}\n")
          }
          if (readmeText.isNotBlank()) {
            append("Extracto del README:\n${readmeText.take(3200)}")
          }
        }.trim()

        _chatState.update {
          it.copy(
            attachedRepoName = repo.fullName,
            attachedRepoContext = contextBlock,
            isLoadingRepoContext = false,
            repoAttachError = null
          )
        }
        persistCurrentSession()
        onSuccess()
      } catch (e: Exception) {
        _chatState.update {
          it.copy(
            isLoadingRepoContext = false,
            repoAttachError = GitHubFormatters.errorMessageSpanish(e)
          )
        }
      }
    }
  }

  fun clearRepoContext() {
    _chatState.update {
      it.copy(
        attachedRepoName = null,
        attachedRepoContext = null,
        repoAttachError = null
      )
    }
    persistCurrentSession()
  }

  fun clearRepoAttachError() {
    _chatState.update { it.copy(repoAttachError = null) }
  }

  fun selectSession(sessionId: String) {
    val target = _chatState.value.savedSessions.firstOrNull { it.id == sessionId } ?: return
    activeJob?.cancel()
    _chatState.update {
      it.copy(
        currentSessionId = target.id,
        messages = target.messages,
        attachedRepoName = target.repoContextName,
        attachedRepoContext = target.repoContextSummary,
        isWaitingFirstToken = false,
        streamingText = "",
        isGenerating = false,
        repoAttachError = null
      )
    }
  }

  fun deleteSession(sessionId: String) {
    val store = historyStore ?: return
    val updated = store.deleteSession(sessionId)
    val deletingCurrent = _chatState.value.currentSessionId == sessionId
    if (deletingCurrent) {
      activeJob?.cancel()
      _chatState.value = AiChatUiState(savedSessions = updated)
    } else {
      _chatState.update { it.copy(savedSessions = updated) }
    }
  }

  fun clearAllHistory() {
    activeJob?.cancel()
    val updated = historyStore?.clearAll().orEmpty()
    _chatState.value = AiChatUiState(savedSessions = updated)
  }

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
    persistCurrentSession()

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
    persistCurrentSession()
  }

  fun clearChat() {
    activeJob?.cancel()
    val existingSessions = _chatState.value.savedSessions
    _chatState.value = AiChatUiState(savedSessions = existingSessions)
  }

  private fun applyRepoContext(
    history: List<ChatMessage>,
    prompt: String
  ): Pair<List<ChatMessage>, String> {
    val repoCtx = _chatState.value.attachedRepoContext
    if (repoCtx.isNullOrBlank()) return history to prompt

    val prefix = "[Contexto del repositorio adjunto en GitPulse]\n$repoCtx\n---\n"
    val firstUserIdx = history.indexOfFirst { !it.isError && it.role == ChatRole.USER && it.text.isNotBlank() }
    return if (firstUserIdx >= 0) {
      val updatedHistory = history.mapIndexed { idx, msg ->
        if (idx == firstUserIdx) msg.copy(text = "$prefix${msg.text}") else msg
      }
      updatedHistory to prompt
    } else {
      history to "${prefix}Consulta: $prompt"
    }
  }

  private fun launchChatTurn(history: List<ChatMessage>, prompt: String) {
    activeJob?.cancel()
    val (contextualHistory, contextualPrompt) = applyRepoContext(history, prompt)
    activeJob = viewModelScope.launch {
      try {
        aiRepository.sendChatMessageStream(
          history = contextualHistory,
          userMessage = contextualPrompt
        ).collect { event ->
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
              persistCurrentSession()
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
              persistCurrentSession()
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      }
    }
  }
}
