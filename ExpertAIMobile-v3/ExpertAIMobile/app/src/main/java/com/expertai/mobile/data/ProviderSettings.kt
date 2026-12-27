package com.expertai.mobile.data

import com.expertai.mobile.ai.ProviderKind
import com.expertai.mobile.ai.ProviderSpec

class ProviderSettings(private val store: SecureKeyStore) {

    fun selectedId(): String = store.getString(K_SELECTED) ?: "gemini"

    fun select(id: String) = store.setString(K_SELECTED, id)

    fun apiKey(id: String): String? =
        store.getString("key_$id")
            ?: if (id == "gemini") store.getString("gemini_api_key") else null

    fun setApiKey(id: String, key: String) = store.setString("key_$id", key)

    fun model(spec: ProviderSpec): String =
        store.getString("model_${spec.id}") ?: spec.defaultModel

    fun setModel(id: String, model: String) = store.setString("model_$id", model)

    fun baseUrl(spec: ProviderSpec): String =
        if (spec.kind == ProviderKind.OPENAI_COMPATIBLE && spec.id == "custom") {
            store.getString("baseurl_${spec.id}").orEmpty()
        } else {
            spec.baseUrl
        }

    fun setBaseUrl(id: String, url: String) = store.setString("baseurl_$id", url)

    fun porcupineKey(): String? = store.getString(K_PORCUPINE)

    fun setPorcupineKey(key: String) = store.setString(K_PORCUPINE, key)

    fun wakeEnabled(): Boolean = store.getString(K_WAKE) == "1"

    fun setWakeEnabled(enabled: Boolean) = store.setString(K_WAKE, if (enabled) "1" else "0")

    private companion object {
        const val K_SELECTED = "selected_provider"
        const val K_PORCUPINE = "porcupine_key"
        const val K_WAKE = "wake_enabled"
    }
}
