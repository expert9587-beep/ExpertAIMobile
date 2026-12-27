package com.expertai.mobile.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class GeminiProvider(
    private val apiKey: String,
    private val model: String
) : AiProvider {

    override val name: String = "Gemini"

    override suspend fun reply(history: List<ChatMessage>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val contents = JSONArray()
                history.forEach { msg ->
                    contents.put(
                        JSONObject()
                            .put("role", if (msg.fromUser) "user" else "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    )
                }

                val body = JSONObject()
                    .put(
                        "systemInstruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT)))
                    )
                    .put("contents", contents)

                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
                val text = Http.postJson(url, mapOf("x-goog-api-key" to apiKey), body)

                JSONObject(text)
                    .getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts").getJSONObject(0)
                    .getString("text")
                    .trim()
            }
        }
}
