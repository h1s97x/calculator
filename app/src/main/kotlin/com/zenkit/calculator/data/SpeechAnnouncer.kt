package com.zenkit.calculator.data

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** 语音播报抽象，便于 ViewModel 与系统 TextToSpeech 解耦。 */
interface SpeechAnnouncer {
    fun speak(text: String)
    fun stop()
    fun shutdown()
}

/** 无 TTS 环境的空实现（测试 / 预览）。 */
object NoopSpeechAnnouncer : SpeechAnnouncer {
    override fun speak(text: String) = Unit
    override fun stop() = Unit
    override fun shutdown() = Unit
}

/**
 * 系统 TextToSpeech 实现（离线中文播报，不访问网络）。
 */
class AndroidSpeechAnnouncer(context: Context) : SpeechAnnouncer, TextToSpeech.OnInitListener {

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext, this)
    private var ready: Boolean = false
    private var pendingText: String? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale.SIMPLIFIED_CHINESE)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.CHINESE)
            }
            tts.setSpeechRate(1.1f)
            ready = true
            // TTS 初始化是异步的：首次播报先暂存，就绪后补播，避免刚进应用按键无声。
            pendingText?.let { speakNow(it) }
        }
        pendingText = null
    }

    override fun speak(text: String) {
        if (text.isBlank()) return
        if (!ready) {
            pendingText = text
            return
        }
        speakNow(text)
    }

    private fun speakNow(text: String) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zenkit-calculator")
    }

    override fun stop() {
        if (ready) tts.stop()
    }

    override fun shutdown() {
        ready = false
        tts.stop()
        tts.shutdown()
    }
}
