package com.expertai.mobile.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Native Anthropic Messages API (Claude). */
class AnthropicProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String
) : AiProvider {

    override val name: String = "Claude"

    override suspend fun reply(history: List<ChatMessage>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject()
                    .put("model", model)
                    .put("max_tokens", 1024)
                    .put("system", SYSTEM_PROMPT)
                    .put("messages", toAnthropicMessages(history))

                val text = Http.postJson(
                    url = baseUrl.trimEnd('/') + "/messages",
                    headers = mapOf(
                        "x-api-key" to apiKey,
                        "anthropic-version" to "2023-06-01"
                    ),
                    body = body
                )

                val content = JSONObject(text).getJSONArray("content")
                buildString {
                    for (i in 0 until content.length()) {
                        val block = content.getJSONObject(i)
                        if (block.optString("type") == "text") append(block.getString("text"))
                    }
                }.trim()
            }
        }

    /** Anthropic needs alternating roles starting with "user", so merge and trim. */
    private fun toAnthropicMessages(history: List<ChatMessage>): JSONArray {
        val out = JSONArray()
        var lastRole: String? = null
        history.forEach { m ->
            val role = if (m.fromUser) "user" else "assistant"
            if (out.length() == 0 && role == "assistant") return@forEach
            if (role == lastRole) {
                val prev = out.getJSONObject(out.length() - 1)
                prev.put("content", prev.getString("content") + "\n" + m.text)
            } else {
                out.put(JSONObject().put("role", role).put("content", m.text))
                lastRole = role
            }
        }
        return out
    }
}
