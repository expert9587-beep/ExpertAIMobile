package com.expertai.mobile.ai

data class ChatMessage(
    val text: String,
    val fromUser: Boolean
)

interface AiProvider {
    val name: String
    suspend fun reply(history: List<ChatMessage>): Result<String>
}

enum class ProviderKind { GEMINI, OPENAI_COMPATIBLE, ANTHROPIC }

data class ProviderSpec(
    val id: String,
    val label: String,
    val kind: ProviderKind,
    val baseUrl: String,
    val defaultModel: String,
    val keyHint: String
)

object Providers {
    val all: List<ProviderSpec> = listOf(
        ProviderSpec("gemini", "Gemini", ProviderKind.GEMINI,
            "https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash", "AIza..."),
        ProviderSpec("anthropic", "Claude", ProviderKind.ANTHROPIC,
            "https://api.anthropic.com/v1", "claude-sonnet-5-6", "sk-ant-..."),
        ProviderSpec("openai", "OpenAI", ProviderKind.OPENAI_COMPATIBLE,
            "https://api.openai.com/v1", "gpt-4o-mini", "sk-..."),
        ProviderSpec("groq", "Groq", ProviderKind.OPENAI_COMPATIBLE,
            "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "gsk_..."),
        ProviderSpec("openrouter", "OpenRouter", ProviderKind.OPENAI_COMPATIBLE,
            "https://openrouter.ai/api/v1", "openai/gpt-4o-mini", "sk-or-..."),
        ProviderSpec("custom", "Custom", ProviderKind.OPENAI_COMPATIBLE,
            "", "", "API key")
    )

    fun byId(id: String): ProviderSpec = all.firstOrNull { it.id == id } ?: all.first()
}

const val SYSTEM_PROMPT = """
Tum ExpertAI ho, ek helpful personal assistant.
User Hindi, English, Hinglish, Bhojpuri ya Marathi mein baat kare to usi language mein jawab do.
Jawab chhote, saaf aur seedhe rakho, kyunki ye bola jayega.
Markdown, bullet points ya special symbols mat use karo.
"""
