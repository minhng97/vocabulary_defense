package com.vocabdefense.app

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONArray
import java.util.Locale

/**
 * Giọng đọc cho game: WebView của Android không có speechSynthesis → shim trong index.html gọi VocabNative.speak(...),
 * ở đây đọc bằng TextToSpeech của máy rồi báo lại trang (__ttsStart / __ttsDone / __ttsVoices) để robot đọc tiếp câu sau.
 */
class TtsHelper(ctx: Context, private val js: (String) -> Unit) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(ctx.applicationContext, this)
    @Volatile private var ready = false
    @Volatile private var langs: List<String> = emptyList()

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        ready = true
        langs = CANDIDATES.filter {
            try { tts.isLanguageAvailable(Locale.forLanguageTag(it)) >= TextToSpeech.LANG_AVAILABLE } catch (e: Exception) { false }
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) { js("window.__ttsStart&&__ttsStart($utteranceId)") }
            override fun onDone(utteranceId: String) { js("window.__ttsDone&&__ttsDone($utteranceId,1)") }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) { js("window.__ttsDone&&__ttsDone($utteranceId,0)") }
            override fun onError(utteranceId: String, errorCode: Int) { js("window.__ttsDone&&__ttsDone($utteranceId,0)") }
        })
        js("window.__ttsVoices&&__ttsVoices(${voicesJson()})")
    }

    fun voicesJson(): String = JSONArray(langs).toString()

    fun speak(id: Int, text: String, lang: String, rate: Float, pitch: Float, volume: Float) {
        if (!ready || text.isBlank()) { js("window.__ttsDone&&__ttsDone($id,0)"); return }
        try {
            tts.setLanguage(Locale.forLanguageTag(lang.replace('_', '-')))
            tts.setSpeechRate(rate.coerceIn(0.3f, 2f))
            tts.setPitch(pitch.coerceIn(0.5f, 2f))
            val p = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f)) }
            tts.speak(text, TextToSpeech.QUEUE_ADD, p, id.toString())
        } catch (e: Exception) {
            js("window.__ttsDone&&__ttsDone($id,0)")
        }
    }

    fun stop() { try { tts.stop() } catch (e: Exception) {} }

    fun shutdown() { try { tts.shutdown() } catch (e: Exception) {} }

    companion object {
        private val CANDIDATES = listOf("en-US", "en-GB", "vi-VN")
    }
}
