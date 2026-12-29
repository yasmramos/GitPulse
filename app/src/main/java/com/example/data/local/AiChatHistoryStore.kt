package com.example.data.local

import android.content.Context
import com.example.data.ai.ChatMessage
import com.example.data.ai.ChatRole
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

data class AiChatSession(
  val id: String,
  val title: String,
  val repoContextName: String? = null,
  val repoContextSummary: String? = null,
  val messages: List<ChatMessage> = emptyList(),
  val updatedAt: Long = System.currentTimeMillis()
)

class AiChatHistoryStore(context: Context) {
  private val file = File(context.applicationContext.filesDir, "ai_chat_history.json")

  fun loadSessions(): List<AiChatSession> {
    if (!file.exists()) return emptyList()
    return runCatching {
      val root = JSONArray(file.readText())
      buildList {
        for (i in 0 until root.length()) {
          val obj = root.optJSONObject(i) ?: continue
          val id = obj.optString("id").ifBlank { continue }
          val title = obj.optString("title").ifBlank { "Conversación" }
          val repoName = obj.optString("repoContextName").takeIf { it.isNotBlank() }
          val repoSummary = obj.optString("repoContextSummary").takeIf { it.isNotBlank() }
          val updatedAt = obj.optLong("updatedAt", 0L)
          val msgsJson = obj.optJSONArray("messages") ?: JSONArray()
          val messages = buildList {
            for (j in 0 until msgsJson.length()) {
              val m = msgsJson.optJSONObject(j) ?: continue
              val msgId = m.optString("id").ifBlank { "$id-$j" }
              val role = if (m.optString("role") == ChatRole.USER.name) ChatRole.USER else ChatRole.MODEL
              val text = m.optString("text")
              val isError = m.optBoolean("isError", false)
              if (text.isNotBlank()) {
                add(ChatMessage(id = msgId, role = role, text = text, isError = isError))
              }
            }
          }
          add(
            AiChatSession(
              id = id,
              title = title,
              repoContextName = repoName,
              repoContextSummary = repoSummary,
              messages = messages,
              updatedAt = updatedAt
            )
          )
        }
      }.sortedByDescending { it.updatedAt }
    }.getOrDefault(emptyList())
  }

  fun saveSession(session: AiChatSession): List<AiChatSession> {
    val current = loadSessions().filterNot { it.id == session.id }
    val updated = (listOf(session) + current)
      .sortedByDescending { it.updatedAt }
      .take(MAX_SESSIONS)
    writeSessions(updated)
    return updated
  }

  fun deleteSession(sessionId: String): List<AiChatSession> {
    val updated = loadSessions().filterNot { it.id == sessionId }
    writeSessions(updated)
    return updated
  }

  fun clearAll(): List<AiChatSession> {
    if (file.exists()) file.delete()
    return emptyList()
  }

  private fun writeSessions(sessions: List<AiChatSession>) {
    val arr = JSONArray()
    sessions.forEach { s ->
      val obj = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        s.repoContextName?.let { put("repoContextName", it) }
        s.repoContextSummary?.let { put("repoContextSummary", it) }
        put("updatedAt", s.updatedAt)
        val msgsArr = JSONArray()
        s.messages.forEach { m ->
          msgsArr.put(
            JSONObject().apply {
              put("id", m.id)
              put("role", m.role.name)
              put("text", m.text)
              put("isError", m.isError)
            }
          )
        }
        put("messages", msgsArr)
      }
      arr.put(obj)
    }
    file.writeText(arr.toString())
  }

  companion object {
    private const val MAX_SESSIONS = 30
  }
}
