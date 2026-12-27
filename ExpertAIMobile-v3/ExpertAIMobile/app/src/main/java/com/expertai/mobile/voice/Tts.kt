package com.expertai.mobile.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Speaks assistant replies. Calls onSpeaking(true/false) so the UI can show state.
 */
class Tts(
    context: Context,
    private val onSpeaking: (Boolean) -> Unit
) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context, this)
    private var ready = false
    private var pending: String? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return

        val hindi = tts.setLanguage(Locale("hi", "IN"))
        if (hindi == TextToSpeech.LANG_MISSING_DATA || hindi == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale("en", "IN"))
        }

        // Voice names depend on the TTS engine. Pick a female-sounding offline voice if one is named so.
        tts.voices
            ?.firstOrNull { it.name.contains("female", ignoreCase = true) && !it.isNetworkConnectionRequired }
            ?.let { tts.voice = it }

        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = onSpeaking(true)
            override fun onDone(utteranceId: String?) = onSpeaking(false)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = onSpeaking(false)
        })

        ready = true
        pending?.let {
            pending = null
            speakNow(it)
        }
    }

    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        speakNow(text)
    }

    fun stop() {
        pending = null
        tts.stop()
        onSpeaking(false)
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    private fun speakNow(text: String) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reply-${System.nanoTime()}")
    }
}
