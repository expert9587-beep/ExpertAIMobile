package com.expertai.mobile.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Works with any service that speaks the OpenAI chat/completions format:
 * OpenAI, Groq, OpenRouter, Mistral, Together, local Ollama, etc.
 */
class OpenAiCompatibleProvider(
    override val name: String,
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String
) : AiProvider {

    override suspend fun reply(history: List<ChatMessage>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(baseUrl.startsWith("http")) { "Base URL sahi nahi hai (https://... se shuru hona chahiye)" }
                require(model.isNotBlank()) { "Model name khaali hai" }

                val messages = JSONArray()
                messages.put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                history.forEach { msg ->
                    messages.put(
                        JSONObject()
                            .put("role", if (msg.fromUser) "user" else "assistant")
                            .put("content", msg.text)
                    )
                }

                val body = JSONObject()
                    .put("model", model)
                    .put("messages", messages)

                val text = Http.postJson(
                    url = baseUrl.trimEnd('/') + "/chat/completions",
                    headers = mapOf("Authorization" to "Bearer $apiKey"),
                    body = body
                )

                JSONObject(text)
                    .getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()
            }
        }
}
