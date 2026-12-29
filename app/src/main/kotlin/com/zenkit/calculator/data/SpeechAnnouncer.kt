package com.zenkit.calculator.data

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** 系统 TextToSpeech 可用性状态。 */
enum class SpeechStatus {
    /** 引擎初始化中。 */
    INITIALIZING,

    /** 引擎可用且中文语音数据就绪。 */
    READY,

    /** 未找到可用的系统语音引擎。 */
    ENGINE_MISSING,

    /** 引擎存在，但缺少中文语音数据（需下载语音包）。 */
    LANGUAGE_MISSING,
}

/** 语音播报抽象，便于 ViewModel 与系统 TextToSpeech 解耦。 */
interface SpeechAnnouncer {
    /** 当前语音可用性，供界面拦截开关并弹窗引导下载语音数据。 */
    val status: StateFlow<SpeechStatus>

    fun speak(text: String)
    fun stop()
    fun shutdown()

    /** 重新检测引擎与语言数据（例如从系统语音设置返回后调用）。 */
    fun refresh() = Unit
}

/** 无 TTS 环境的空实现（测试 / 预览）。 */
object NoopSpeechAnnouncer : SpeechAnnouncer {
    override val status: StateFlow<SpeechStatus> = MutableStateFlow(SpeechStatus.READY)
    override fun speak(text: String) = Unit
    override fun stop() = Unit
    override fun shutdown() = Unit
}

/**
 * 系统 TextToSpeech 实现（离线中文播报，不访问网络）。
 * 初始化后检测引擎与中文语音数据是否就绪，并在 [status] 中如实上报，
 * 避免缺少语音包时开关打开却静默无声。
 */
class AndroidSpeechAnnouncer(context: Context) : SpeechAnnouncer, TextToSpeech.OnInitListener {

    private val appContext: Context = context.applicationContext
    private var tts: TextToSpeech? = null
    private var initialized: Boolean = false
    private var ready: Boolean = false
    private var pendingText: String? = null
    private val _status = MutableStateFlow(SpeechStatus.INITIALIZING)
    override val status: StateFlow<SpeechStatus> = _status.asStateFlow()

    init {
        // 构造函数抛异常时按引擎缺失处理，避免状态停留在初始化中导致按键静默无反馈。
        tts = runCatching { TextToSpeech(appContext, this) }.getOrNull()
        if (tts == null) _status.value = SpeechStatus.ENGINE_MISSING
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            initialized = false
            ready = false
            pendingText = null
            _status.value = SpeechStatus.ENGINE_MISSING
            return
        }
        initialized = true
        applyChineseLanguage()
    }

    private fun applyChineseLanguage() {
        val engine = tts ?: run {
            ready = false
            _status.value = SpeechStatus.ENGINE_MISSING
            return
        }
        val result = runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val chinese = if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { engine.setLanguage(Locale.CHINESE) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        } else {
            result
        }
        if (chinese == TextToSpeech.LANG_MISSING_DATA || chinese == TextToSpeech.LANG_NOT_SUPPORTED) {
            ready = false
            pendingText = null
            _status.value = SpeechStatus.LANGUAGE_MISSING
            return
        }
        engine.setSpeechRate(1.1f)
        ready = true
        _status.value = SpeechStatus.READY
        // TTS 初始化是异步的：首次播报先暂存，就绪后补播，避免刚进应用按键无声。
        pendingText?.let { speakNow(it) }
        pendingText = null
    }

    override fun refresh() {
        if (ready) return
        if (initialized) {
            // 引擎在，重新检查中文语音数据是否已下载完成。
            applyChineseLanguage()
        } else if (_status.value == SpeechStatus.ENGINE_MISSING) {
            // 引擎缺失时重新绑定一次，系统安装或启用了新引擎后即可恢复。
            val old = tts
            tts = null
            runCatching {
                old?.stop()
                old?.shutdown()
            }
            _status.value = SpeechStatus.INITIALIZING
            tts = runCatching { TextToSpeech(appContext, this) }.getOrNull()
            if (tts == null) _status.value = SpeechStatus.ENGINE_MISSING
        }
    }

    override fun speak(text: String) {
        if (text.isBlank()) return
        when {
            ready -> speakNow(text)
            _status.value == SpeechStatus.INITIALIZING -> pendingText = text
            else -> Unit
        }
    }

    private fun speakNow(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zenkit-calculator")
    }

    override fun stop() {
        // 取消初始化期间排队等待补播的文本，避免关闭语音后仍补播。
        pendingText = null
        if (ready) tts?.stop()
    }

    override fun shutdown() {
        ready = false
        pendingText = null
        val old = tts
        tts = null
        runCatching {
            old?.stop()
            old?.shutdown()
        }
    }
}

/**
 * 尝试打开系统「文字转语音」设置或语音数据安装页，返回是否成功启动。
 * 依次尝试 TTS 专属设置页、系统语音数据安装页与通用设置页。
 */
fun openSystemTtsSettings(context: Context): Boolean {
    val candidates = listOf(
        Intent("com.android.settings.TTS_SETTINGS"),
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in candidates) {
        val started = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (started) return true
    }
    return false
}
