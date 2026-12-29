package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private const val CHAT_SYSTEM_CONTEXT =
  "Instrucciones del asistente: Eres el asistente técnico interactivo de GitPulse " +
    "(cliente de GitHub para Android). Responde siempre en español de forma clara, concisa y " +
    "práctica usando Markdown. Mantén el contexto de toda la conversación e incluye ejemplos " +
    "de código o comandos Git cuando sean útiles."

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded"
)

enum class ChatRole { USER, MODEL }

data class ChatMessage(
  val id: String,
  val role: ChatRole,
  val text: String,
  val isError: Boolean = false
)

sealed interface AiUiState {
  data object Idle : AiUiState
  data object Loading : AiUiState
  data class Streaming(val text: String) : AiUiState
  data class Success(val text: String) : AiUiState
  data class Error(val message: String) : AiUiState
}

interface AiRepository {
  fun summarizeRepositoryStream(
    repoName: String,
    description: String?,
    readmeContent: String?
  ): Flow<AiUiState>

  fun sendChatMessageStream(
    history: List<ChatMessage>,
    userMessage: String
  ): Flow<AiUiState>

  fun explainCodeFileStream(
    fileName: String,
    codeContent: String
  ): Flow<AiUiState>

  fun reviewPullRequestStream(
    repoName: String,
    prNumber: Int,
    prTitle: String,
    prBody: String?,
    diffSummary: String
  ): Flow<AiUiState>

  fun diagnoseWorkflowFailureStream(
    repoName: String,
    workflowName: String,
    branch: String?,
    failedJobsSummary: String
  ): Flow<AiUiState>

  fun draftIssueBodyStream(
    repoName: String,
    issueTitle: String,
    notes: String
  ): Flow<AiUiState>

  fun generateCommitMessageStream(
    fileName: String,
    originalSnippet: String,
    updatedSnippet: String
  ): Flow<AiUiState>

  fun draftPullRequestBodyStream(
    repoName: String,
    prTitle: String,
    baseBranch: String,
    headBranch: String,
    notes: String
  ): Flow<AiUiState>

  fun explainCommitDiffStream(
    repoName: String,
    commitTitle: String,
    diffSummary: String
  ): Flow<AiUiState>

  fun summarizeReleaseNotesStream(
    repoName: String,
    tagName: String,
    releaseBody: String
  ): Flow<AiUiState>

  fun draftReleaseNotesStream(
    repoName: String,
    tagName: String,
    releaseTitle: String,
    notes: String
  ): Flow<AiUiState>

  fun diagnoseActionLogStream(
    repoName: String,
    jobName: String,
    logTail: String
  ): Flow<AiUiState>
}

class FirebaseAiRepository : AiRepository {

  private fun createModel(
    modelName: String,
    level: ThinkingLevel
  ): GenerativeModel = Firebase.ai.generativeModel(
    modelName = modelName,
    generationConfig = generationConfig {
      thinkingConfig = thinkingConfig {
        thinkingLevel = level
      }
    }
  )

  // Lazy initialization avoids calling Firebase.ai before App Check is configured
  private val primaryModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private fun readableErrorMessage(e: Exception, fallback: String): String {
    val raw = if (e is UnknownException) {
      e.cause?.localizedMessage?.trim().takeUnless { it.isNullOrEmpty() } ?: e.localizedMessage
    } else {
      e.localizedMessage
    }
    if (raw != null && (raw.contains("Default FirebaseApp is not initialized", ignoreCase = true) ||
        raw.contains("FirebaseApp.initializeApp", ignoreCase = true))
    ) {
      return "Firebase no está inicializado en este APK (falta app/google-services.json en la compilación). " +
        "Configura el secret GOOGLE_SERVICES_JSON en GitHub Actions o incluye app/google-services.json y vuelve a compilar."
    }
    return raw?.takeIf { it.isNotBlank() } ?: fallback
  }

  private suspend fun <T> runWithFallback(
    block: suspend (GenerativeModel) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  private fun buildConversationContents(
    history: List<ChatMessage>,
    userMessage: String
  ): List<Content> {
    val turns = mutableListOf<Pair<ChatRole, String>>()
    history
      .filter { !it.isError && it.text.isNotBlank() }
      .takeLast(20)
      .forEach { msg ->
        val last = turns.lastOrNull()
        if (last != null && last.first == msg.role) {
          turns[turns.lastIndex] = msg.role to "${last.second}\n\n${msg.text}"
        } else {
          turns.add(msg.role to msg.text)
        }
      }

    while (turns.isNotEmpty() && turns.first().first != ChatRole.USER) {
      turns.removeAt(0)
    }

    val lastTurn = turns.lastOrNull()
    if (lastTurn != null && lastTurn.first == ChatRole.USER) {
      turns[turns.lastIndex] = ChatRole.USER to "${lastTurn.second}\n\n$userMessage"
    } else {
      turns.add(ChatRole.USER to userMessage)
    }

    // Include concise system guidance in the first user turn to avoid role issues
    // when serializing systemInstruction on some Firebase AI SDK versions.
    val first = turns.first()
    turns[0] = ChatRole.USER to "$CHAT_SYSTEM_CONTEXT\n\n${first.second}"

    return turns.map { (role, text) ->
      content(role = if (role == ChatRole.USER) "user" else "model") {
        text(text)
      }
    }
  }

  override fun summarizeRepositoryStream(
    repoName: String,
    description: String?,
    readmeContent: String?
  ): Flow<AiUiState> = flow {
    emit(AiUiState.Loading)
    val prompt = """
      Eres un ingeniero de software experto integrado en GitPulse (cliente de GitHub).
      Genera un resumen conciso y bien estructurado EN ESPAÑOL del repositorio '$repoName'.

      Descripción: ${description ?: "No proporcionada"}

      Extracto del README:
      ${readmeContent?.take(4500) ?: "No disponible"}

      Usa formato Markdown limpio con estas secciones:
      ### Resumen ejecutivo
      (Qué hace este proyecto y qué problema resuelve)
      ### Características principales
      - Lista breve de puntos clave
      ### Stack y tecnologías
      - Lenguajes, frameworks o herramientas principales
      ### Cuándo usarlo
      (Caso de uso ideal en 1-2 frases)
    """.trimIndent()

    try {
      val fullText = runWithFallback { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            emit(AiUiState.Streaming(accumulated.toString()))
          }
        }
        accumulated.toString()
      }
      if (fullText.isNotBlank()) {
        emit(AiUiState.Success(fullText))
      } else {
        emit(AiUiState.Error("Gemini devolvió una respuesta vacía. Inténtalo de nuevo."))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Gemini streaming timed out after fallback attempt", e)
      emit(AiUiState.Error("Se agotó el tiempo de espera. Comprueba tu conexión e inténtalo de nuevo."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(
        TAG,
        "Firebase AI generation failed: ${e::class.simpleName} cause=${e.cause?.javaClass?.name}:${e.cause?.message}",
        e
      )
      emit(AiUiState.Error(readableErrorMessage(e, "Error al generar respuesta con Gemini.")))
    }
  }

  override fun sendChatMessageStream(
    history: List<ChatMessage>,
    userMessage: String
  ): Flow<AiUiState> = flow {
    emit(AiUiState.Loading)
    val conversationContents = buildConversationContents(history, userMessage)

    try {
      val fullText = runWithFallback { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(conversationContents).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            emit(AiUiState.Streaming(accumulated.toString()))
          }
        }
        accumulated.toString()
      }
      if (fullText.isNotBlank()) {
        emit(AiUiState.Success(fullText))
      } else {
        emit(AiUiState.Error("Gemini devolvió una respuesta vacía. Inténtalo de nuevo."))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Gemini chat timed out after fallback attempt", e)
      emit(AiUiState.Error("Se agotó el tiempo de espera. Comprueba tu conexión e inténtalo de nuevo."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(
        TAG,
        "Firebase AI chat failed: ${e::class.simpleName} cause=${e.cause?.javaClass?.name}:${e.cause?.message}",
        e
      )
      emit(AiUiState.Error(readableErrorMessage(e, "Error al conversar con Gemini.")))
    }
  }

  override fun explainCodeFileStream(
    fileName: String,
    codeContent: String
  ): Flow<AiUiState> = flow {
    emit(AiUiState.Loading)
    val prompt = """
      Eres un ingeniero senior en GitPulse. Explica EN ESPAÑOL y en Markdown el archivo '$fileName'.
      Indica brevemente:
      ### Propósito
      ### Partes clave
      ### Posibles mejoras o detalles a tener en cuenta

      Código (extracto):
      ${codeContent.take(6000)}
    """.trimIndent()

    try {
      val fullText = runWithFallback { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            emit(AiUiState.Streaming(accumulated.toString()))
          }
        }
        accumulated.toString()
      }
      if (fullText.isNotBlank()) {
        emit(AiUiState.Success(fullText))
      } else {
        emit(AiUiState.Error("Gemini devolvió una respuesta vacía."))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Explain file timed out", e)
      emit(AiUiState.Error("Tiempo de espera agotado al explicar el archivo."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Explain file failed: ${e::class.simpleName}", e)
      emit(AiUiState.Error(readableErrorMessage(e, "No se pudo explicar el archivo.")))
    }
  }

  private fun streamPrompt(
    prompt: String,
    timeoutMessage: String,
    fallbackError: String,
    logLabel: String
  ): Flow<AiUiState> = flow {
    emit(AiUiState.Loading)
    try {
      val fullText = runWithFallback { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            emit(AiUiState.Streaming(accumulated.toString()))
          }
        }
        accumulated.toString()
      }
      if (fullText.isNotBlank()) {
        emit(AiUiState.Success(fullText))
      } else {
        emit(AiUiState.Error("Gemini devolvió una respuesta vacía."))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "$logLabel timed out", e)
      emit(AiUiState.Error(timeoutMessage))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "$logLabel failed: ${e::class.simpleName}", e)
      emit(AiUiState.Error(readableErrorMessage(e, fallbackError)))
    }
  }

  override fun reviewPullRequestStream(
    repoName: String,
    prNumber: Int,
    prTitle: String,
    prBody: String?,
    diffSummary: String
  ): Flow<AiUiState> {
    val prompt = """
      Eres un revisor senior de código en GitPulse. Revisa EN ESPAÑOL y en formato Markdown conciso el Pull Request #$prNumber de '$repoName'.
      Título: $prTitle
      Descripción: ${prBody?.take(1200) ?: "Sin descripción"}

      Extracto de cambios (diff):
      ${diffSummary.take(6500)}

      Organiza tu respuesta con:
      ### Resumen del cambio
      ### Puntos positivos
      ### Riesgos o sugerencias de mejora
      ### Recomendación (Aprobar / Solicitar cambios / Revisar a fondo)
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al revisar el PR.",
      fallbackError = "No se pudo revisar el Pull Request.",
      logLabel = "Review PR"
    )
  }

  override fun diagnoseWorkflowFailureStream(
    repoName: String,
    workflowName: String,
    branch: String?,
    failedJobsSummary: String
  ): Flow<AiUiState> {
    val prompt = """
      Eres un experto en CI/CD y GitHub Actions en GitPulse. Diagnostica EN ESPAÑOL y en Markdown el fallo del workflow '$workflowName' en '$repoName' (rama: ${branch ?: "desconocida"}).

      Jobs y pasos reportados:
      ${failedJobsSummary.take(4500)}

      Incluye:
      ### Causa probable
      ### Pasos para depurar
      ### Posibles soluciones rápidas
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al diagnosticar el workflow.",
      fallbackError = "No se pudo diagnosticar el fallo de Actions.",
      logLabel = "Diagnose workflow"
    )
  }

  override fun draftIssueBodyStream(
    repoName: String,
    issueTitle: String,
    notes: String
  ): Flow<AiUiState> {
    val prompt = """
      Eres un ingeniero de producto y software en GitPulse. Redacta en español y en formato Markdown limpio el cuerpo de un issue de GitHub para el repositorio '$repoName'.
      Título: $issueTitle
      Notas iniciales del usuario: ${notes.ifBlank { "(solo el título)" }}

      Devuelve SOLO el cuerpo en Markdown listo para pegar en GitHub, con secciones breves (Descripción, Contexto / Pasos, Criterios esperados). No agregues saludos ni explicaciones extra.
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al redactar el borrador.",
      fallbackError = "No se pudo redactar el issue con IA.",
      logLabel = "Draft issue"
    )
  }

  override fun generateCommitMessageStream(
    fileName: String,
    originalSnippet: String,
    updatedSnippet: String
  ): Flow<AiUiState> {
    val prompt = """
      Genera UN solo mensaje de commit conciso en formato Conventional Commits (en español o inglés breve, máximo 72 caracteres, sin comillas ni markdown) para el cambio en el archivo '$fileName'.
      Antes (extracto):
      ${originalSnippet.take(1500)}
      Después (extracto):
      ${updatedSnippet.take(1500)}
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al sugerir mensaje.",
      fallbackError = "No se pudo sugerir el mensaje de commit.",
      logLabel = "Commit message"
    )
  }

  override fun draftPullRequestBodyStream(
    repoName: String,
    prTitle: String,
    baseBranch: String,
    headBranch: String,
    notes: String
  ): Flow<AiUiState> {
    val prompt = """
      Redacta en español y en formato Markdown limpio la descripción de un Pull Request para '$repoName' ($headBranch → $baseBranch).
      Título: $prTitle
      Notas: ${notes.ifBlank { "(solo el título)" }}
      Devuelve SOLO el cuerpo en Markdown con secciones breves (Resumen, Cambios realizados, Checklist de pruebas).
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al redactar el PR.",
      fallbackError = "No se pudo redactar la descripción del PR.",
      logLabel = "Draft PR"
    )
  }

  override fun explainCommitDiffStream(
    repoName: String,
    commitTitle: String,
    diffSummary: String
  ): Flow<AiUiState> {
    val prompt = """
      Eres un desarrollador senior en GitPulse. Explica de forma clara y concisa en español (con viñetas Markdown) qué cambia este commit en '$repoName', cuál es su impacto y si ves algún riesgo o mejora.
      Mensaje: $commitTitle
      Extracto de diff:
      ${diffSummary.take(4500)}
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al explicar el commit.",
      fallbackError = "No se pudo explicar el commit con IA.",
      logLabel = "Explain commit"
    )
  }

  override fun summarizeReleaseNotesStream(
    repoName: String,
    tagName: String,
    releaseBody: String
  ): Flow<AiUiState> {
    val prompt = """
      Resume en español (máximo 6 viñetas claras en Markdown) las novedades principales, correcciones y cambios importantes (breaking changes) de la release '$tagName' de '$repoName'.
      Notas originales:
      ${releaseBody.take(4500)}
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al resumir la release.",
      fallbackError = "No se pudo resumir la release con IA.",
      logLabel = "Summarize release"
    )
  }

  override fun draftReleaseNotesStream(
    repoName: String,
    tagName: String,
    releaseTitle: String,
    notes: String
  ): Flow<AiUiState> {
    val prompt = """
      Redacta en español y en Markdown limpio las notas de lanzamiento para la release '$tagName' (${releaseTitle.ifBlank { tagName }}) del repositorio '$repoName'.
      Notas iniciales del usuario: ${notes.ifBlank { "(solo versión)" }}
      Devuelve SOLO el cuerpo en Markdown con secciones breves (Novedades, Correcciones, Notas de actualización).
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al redactar notas.",
      fallbackError = "No se pudieron redactar las notas con IA.",
      logLabel = "Draft release"
    )
  }

  override fun diagnoseActionLogStream(
    repoName: String,
    jobName: String,
    logTail: String
  ): Flow<AiUiState> {
    val prompt = """
      Eres un ingeniero DevOps experto en GitHub Actions. Analiza EN ESPAÑOL y en Markdown el fragmento final del log del job '$jobName' en '$repoName'.

      Extracto del log:
      ${logTail.takeLast(6000)}

      Organiza tu diagnóstico en:
      ### Error detectado
      ### Causa probable
      ### Solución recomendada
    """.trimIndent()
    return streamPrompt(
      prompt = prompt,
      timeoutMessage = "Tiempo de espera agotado al analizar el log.",
      fallbackError = "No se pudo analizar el log con IA.",
      logLabel = "Diagnose action log"
    )
  }
}
