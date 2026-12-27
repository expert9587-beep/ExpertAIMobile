package com.expertai.mobile.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.expertai.mobile.ai.AiProvider
import com.expertai.mobile.ai.AnthropicProvider
import com.expertai.mobile.ai.ChatMessage
import com.expertai.mobile.ai.GeminiProvider
import com.expertai.mobile.ai.OpenAiCompatibleProvider
import com.expertai.mobile.ai.ProviderKind
import com.expertai.mobile.ai.Providers
import com.expertai.mobile.data.AppDb
import com.expertai.mobile.data.MessageEntity
import com.expertai.mobile.data.ProviderSettings
import com.expertai.mobile.data.SecureKeyStore
import com.expertai.mobile.device.Command
import com.expertai.mobile.device.CommandRouter
import com.expertai.mobile.device.DeviceController
import com.expertai.mobile.voice.SpeechInput
import com.expertai.mobile.voice.Tts
import com.expertai.mobile.voice.WakeBus
import com.expertai.mobile.voice.WakeWordService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val YES_WORDS = listOf("haan", "ha", "yes", "kar do", "karo", "ok", "bilkul", "theek hai")
private val NO_WORDS = listOf("nahi", "no", "mat", "cancel", "rehne do")

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val providerId: String = "gemini",
    val providerLabel: String = "Gemini",
    val hasApiKey: Boolean = false,
    val showSettings: Boolean = false,
    val isListening: Boolean = false,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val wakeOn: Boolean = false,
    val partialText: String = "",
    val error: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val settings = ProviderSettings(SecureKeyStore(application))
    private val dao = AppDb.get(application).messages()
    private val device = DeviceController(application)
    private val speech = SpeechInput(application)
    private val tts = Tts(application) { speaking ->
        _state.update { it.copy(isSpeaking = speaking) }
    }

    /** A device command waiting for the user's yes/no. */
    private var pending: Command? = null

    init {
        refreshProviderState()
        _state.update { it.copy(wakeOn = settings.wakeEnabled()) }

        viewModelScope.launch {
            dao.observeAll().collect { list ->
                _state.update { s -> s.copy(messages = list.map { ChatMessage(it.text, it.fromUser) }) }
            }
        }
        viewModelScope.launch {
            WakeBus.events.collect { startListening() }
        }
    }

    private fun refreshProviderState() {
        val spec = Providers.byId(settings.selectedId())
        val hasKey = settings.apiKey(spec.id) != null
        _state.update {
            it.copy(
                providerId = spec.id,
                providerLabel = spec.label,
                hasApiKey = hasKey,
                showSettings = it.showSettings || !hasKey
            )
        }
    }

    fun toggleSettings() = _state.update { it.copy(showSettings = !it.showSettings) }

    fun hasKeyFor(id: String): Boolean = settings.apiKey(id) != null
    fun modelFor(id: String): String = settings.model(Providers.byId(id))
    fun baseUrlFor(id: String): String = settings.baseUrl(Providers.byId(id))

    fun saveProviderSettings(id: String, apiKey: String, model: String, baseUrl: String) {
        val spec = Providers.byId(id)
        settings.select(spec.id)
        if (apiKey.isNotBlank()) settings.setApiKey(spec.id, apiKey)
        if (model.isNotBlank()) settings.setModel(spec.id, model)
        if (spec.kind == ProviderKind.OPENAI_COMPATIBLE && spec.id == "custom") {
            settings.setBaseUrl(spec.id, baseUrl)
        }
        refreshProviderState()
        _state.update { it.copy(error = null, showSettings = false) }
    }

    fun clearChat() {
        viewModelScope.launch { dao.clear() }
    }

    fun savePorcupineKey(key: String) {
        if (key.isBlank()) return
        settings.setPorcupineKey(key.trim())
        _state.update { it.copy(error = null) }
    }

    fun setWakeWord(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled && settings.porcupineKey() == null) {
            _state.update { it.copy(error = "Pehle Settings mein Picovoice AccessKey daalo") }
            return
        }
        settings.setWakeEnabled(enabled)
        if (enabled) WakeWordService.start(app) else WakeWordService.stop(app)
        _state.update { it.copy(wakeOn = enabled) }
    }

    private fun buildProvider(): AiProvider? {
        val spec = Providers.byId(settings.selectedId())
        val key = settings.apiKey(spec.id) ?: return null
        val model = settings.model(spec)
        return when (spec.kind) {
            ProviderKind.GEMINI -> GeminiProvider(key, model)
            ProviderKind.ANTHROPIC -> AnthropicProvider(settings.baseUrl(spec), key, model)
            ProviderKind.OPENAI_COMPATIBLE -> OpenAiCompatibleProvider(
                name = spec.label,
                baseUrl = settings.baseUrl(spec),
                apiKey = key,
                model = model
            )
        }
    }

    fun startListening() {
        tts.stop()
        if (_state.value.wakeOn) WakeWordService.pause(getApplication())
        _state.update { it.copy(isListening = true, partialText = "", error = null) }
        speech.listen(
            onPartial = { partial -> _state.update { it.copy(partialText = partial) } },
            onResult = { text ->
                _state.update { it.copy(isListening = false, partialText = "") }
                resumeWakeIfOn()
                handleInput(text)
            },
            onFail = { message ->
                _state.update { it.copy(isListening = false, partialText = "", error = message) }
                resumeWakeIfOn()
            }
        )
    }

    fun stopListening() {
        speech.stop()
        _state.update { it.copy(isListening = false, partialText = "") }
        resumeWakeIfOn()
    }

    fun stopSpeaking() = tts.stop()

    fun sendMessage(text: String) = handleInput(text)

    private fun resumeWakeIfOn() {
        if (_state.value.wakeOn) WakeWordService.resume(getApplication())
    }

    /** Routes typed or spoken input: yes/no for pending action, device command, or AI. */
    private fun handleInput(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase()

        pending?.let { cmd ->
            pending = null
            if (YES_WORDS.any { lower == it || lower.startsWith("$it ") }) {
                finishTurn(clean, device.execute(cmd))
                return
            }
            if (NO_WORDS.any { lower == it || lower.startsWith("$it ") }) {
                finishTurn(clean, "Theek hai, cancel kar diya")
                return
            }
        }

        val cmd = CommandRouter.parse(clean)
        when {
            cmd == null -> sendToAi(clean)
            cmd.needsConfirmation -> {
                pending = cmd
                finishTurn(clean, CommandRouter.describe(cmd) + " Haan ya nahi bolo.")
            }
            else -> finishTurn(clean, device.execute(cmd))
        }
    }

    /** Stores a turn that was handled locally (device command) and speaks the result. */
    private fun finishTurn(user: String, reply: String) {
        viewModelScope.launch {
            dao.insert(MessageEntity(text = user, fromUser = true))
            dao.insert(MessageEntity(text = reply, fromUser = false))
        }
        tts.speak(reply)
    }

    private fun sendToAi(text: String) {
        val provider = buildProvider()
        if (provider == null) {
            val label = _state.value.providerLabel
            _state.update {
                it.copy(error = "Pehle Settings mein $label ki API key daalo", showSettings = true)
            }
            return
        }
        val history = _state.value.messages + ChatMessage(text, fromUser = true)
        _state.update { it.copy(isThinking = true, error = null) }

        viewModelScope.launch {
            dao.insert(MessageEntity(text = text, fromUser = true))
            provider.reply(history.takeLast(CONTEXT_WINDOW))
                .onSuccess { reply ->
                    dao.insert(MessageEntity(text = reply, fromUser = false))
                    _state.update { it.copy(isThinking = false) }
                    tts.speak(reply)
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(isThinking = false, error = e.message ?: "Kuch gadbad ho gayi")
                    }
                }
        }
    }

    override fun onCleared() {
        speech.release()
        tts.shutdown()
        super.onCleared()
    }

    private companion object {
        const val CONTEXT_WINDOW = 20
    }
}
