package com.lexipulse.vocab.data

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class OfflineTtsManager(context: Context) {

    private var tts: TextToSpeech? = null
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _statusMessage = MutableStateFlow("正在初始化本地语音引擎…")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private var currentAccentUk: Boolean = false
    private var currentRate: Float = 1.0f

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        val result = engine.setLanguage(Locale.US)
                        val ok = result != TextToSpeech.LANG_MISSING_DATA &&
                            result != TextToSpeech.LANG_NOT_SUPPORTED
                        _isReady.value = ok
                        _statusMessage.value = if (ok) {
                            "离线英语朗读已就绪"
                        } else {
                            "系统缺少离线英语语音包，可正常静默记背"
                        }
                    }
                } else {
                    _isReady.value = false
                    _statusMessage.value = "当前设备未启用 TTS 服务，可正常静默记背"
                }
            }
        } catch (_: Throwable) {
            _isReady.value = false
            _statusMessage.value = "TTS 引擎不可用，可正常静默记背"
        }
    }

    fun applySettings(accentUk: Boolean, speechRate: Float) {
        currentAccentUk = accentUk
        currentRate = speechRate.coerceIn(0.6f, 1.5f)
        val engine = tts ?: return
        if (!_isReady.value) return
        val locale = if (accentUk) Locale.UK else Locale.US
        val res = engine.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        engine.setSpeechRate(currentRate)
    }

    fun speak(text: String) {
        val engine = tts ?: return
        if (!_isReady.value || text.isBlank()) return
        try {
            engine.setSpeechRate(currentRate)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lexipulse_${text.hashCode()}")
        } catch (_: Throwable) {
            // Safe ignore on emulator devices without audio service
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
    }
}
