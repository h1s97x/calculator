package com.zenkit.calculator.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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

    /** 未找到可用的系统语音引擎，或引擎初始化超时。 */
    ENGINE_MISSING,

    /** 引擎存在，但缺少中文语音数据（需下载语音包）。 */
    LANGUAGE_MISSING,

    /** 引擎与语音数据就绪，但播报调用或合成过程失败。 */
    FAILED,
}

/** 语音不可用（缺引擎 / 缺中文语音数据 / 初始化或播报失败），需拦截开启并引导处理。 */
val SpeechStatus.isUnavailable: Boolean
    get() = this == SpeechStatus.ENGINE_MISSING ||
        this == SpeechStatus.LANGUAGE_MISSING ||
        this == SpeechStatus.FAILED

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
 * 避免缺少语音包或引擎绑定失败时开关打开却静默无声。
 *
 * 真机容错：
 * - 默认引擎初始化失败或超时（5 秒）时，依次尝试系统内其它已安装的 TTS 引擎；
 * - 任一引擎缺少中文数据时继续尝试下一个，全部尝试完仍不可用再上报 [SpeechStatus.LANGUAGE_MISSING]；
 * - 监听播报进度，[TextToSpeech.speak] 返回错误或合成回调失败时上报 [SpeechStatus.FAILED]，不静默。
 */
class AndroidSpeechAnnouncer(context: Context) : SpeechAnnouncer {

    private val appContext: Context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var generation: Int = 0
    private var ready: Boolean = false
    private var pendingText: String? = null
    private var utteranceSeq: Int = 0
    private val triedEngines = mutableSetOf<String?>()
    private var sawEngineWithoutChinese: Boolean = false
    private val _status = MutableStateFlow(SpeechStatus.INITIALIZING)
    override val status: StateFlow<SpeechStatus> = _status.asStateFlow()

    private val initTimeout = Runnable {
        if (!ready && _status.value == SpeechStatus.INITIALIZING) {
            // 某些真机引擎长时间不回调 onInit：按本次引擎初始化失败处理，继续尝试后备引擎。
            advanceToNextEngine()
        }
    }

    init {
        bindEngine(null)
    }

    /** 绑定指定包名的引擎；[enginePackage] 为 null 表示系统默认引擎。 */
    private fun bindEngine(enginePackage: String?) {
        generation += 1
        val gen = generation
        triedEngines += enginePackage
        releaseEngine()
        _status.value = SpeechStatus.INITIALIZING
        handler.removeCallbacks(initTimeout)
        handler.postDelayed(initTimeout, INIT_TIMEOUT_MS)
        // 构造函数抛异常时按引擎不可用处理，继续尝试后备引擎，避免停留在初始化中导致按键静默无反馈。
        val created = runCatching {
            val listener = TextToSpeech.OnInitListener { status -> handleInit(gen, status) }
            if (enginePackage == null) {
                TextToSpeech(appContext, listener)
            } else {
                TextToSpeech(appContext, listener, enginePackage)
            }
        }.getOrNull()
        if (created == null) {
            handler.removeCallbacks(initTimeout)
            if (gen == generation) advanceToNextEngine()
            return
        }
        tts = created
    }

    private fun handleInit(gen: Int, status: Int) {
        if (gen != generation) return
        handler.removeCallbacks(initTimeout)
        if (status != TextToSpeech.SUCCESS || tts == null) {
            advanceToNextEngine()
            return
        }
        applyChineseLanguage(gen)
    }

    private fun applyChineseLanguage(gen: Int) {
        val engine = tts ?: run {
            advanceToNextEngine()
            return
        }
        val chinese = CHINESE_LOCALES.any { locale ->
            val result = runCatching { engine.setLanguage(locale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            result >= TextToSpeech.LANG_AVAILABLE
        }
        if (!chinese) {
            sawEngineWithoutChinese = true
            advanceToNextEngine()
            return
        }
        runCatching {
            engine.setSpeechRate(1.1f)
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            engine.setOnUtteranceProgressListener(utteranceListener(gen))
        }
        ready = true
        _status.value = SpeechStatus.READY
        // TTS 初始化是异步的：首次播报先暂存，就绪后补播，避免刚进应用按键无声。
        val pending = pendingText
        pendingText = null
        if (pending != null) speakNow(pending)
    }

    private fun utteranceListener(gen: Int): UtteranceProgressListener =
        object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) = Unit

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = onSpeechError(gen)

            override fun onError(utteranceId: String?, errorCode: Int) = onSpeechError(gen)
        }

    private fun onSpeechError(gen: Int) {
        if (gen != generation) return
        failSpeech()
    }

    private fun failSpeech() {
        if (_status.value == SpeechStatus.READY) {
            ready = false
            pendingText = null
            _status.value = SpeechStatus.FAILED
        }
    }

    /** 当前引擎不可用时尝试下一个已安装的 TTS 引擎；全部失败后上报明确状态。 */
    private fun advanceToNextEngine() {
        handler.removeCallbacks(initTimeout)
        releaseEngine()
        val next = installedEnginePackages().firstOrNull { it !in triedEngines }
        if (next != null) {
            bindEngine(next)
            return
        }
        pendingText = null
        _status.value = if (sawEngineWithoutChinese) {
            SpeechStatus.LANGUAGE_MISSING
        } else {
            SpeechStatus.ENGINE_MISSING
        }
    }

    private fun installedEnginePackages(): List<String> {
        val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
        val services = runCatching {
            @Suppress("DEPRECATION")
            appContext.packageManager.queryIntentServices(intent, 0)
        }.getOrDefault(emptyList())
        return services.mapNotNull { it.serviceInfo?.packageName }
            .filter { it != appContext.packageName }
            .distinct()
    }

    private fun releaseEngine() {
        ready = false
        val old = tts
        tts = null
        runCatching {
            old?.stop()
            old?.shutdown()
        }
    }

    override fun refresh() {
        if (ready || _status.value == SpeechStatus.INITIALIZING) return
        // 引擎缺失或语音数据下载完成后，重新从默认引擎开始完整检测。
        triedEngines.clear()
        sawEngineWithoutChinese = false
        bindEngine(null)
    }

    override fun speak(text: String) {
        if (text.isBlank()) return
        when (_status.value) {
            SpeechStatus.READY -> speakNow(text)
            SpeechStatus.INITIALIZING -> pendingText = text
            else -> Unit
        }
    }

    private fun speakNow(text: String) {
        val engine = tts ?: run {
            failSpeech()
            return
        }
        utteranceSeq += 1
        val result = runCatching {
            engine.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "zenkit-calculator-$utteranceSeq",
            )
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) failSpeech()
    }

    override fun stop() {
        // 取消初始化期间排队等待补播的文本，避免关闭语音后仍补播。
        pendingText = null
        if (ready) runCatching { tts?.stop() }
    }

    override fun shutdown() {
        generation += 1
        handler.removeCallbacks(initTimeout)
        ready = false
        pendingText = null
        releaseEngine()
    }

    private companion object {
        const val INIT_TIMEOUT_MS = 5_000L

        val CHINESE_LOCALES = listOf(
            Locale.SIMPLIFIED_CHINESE,
            Locale.CHINESE,
            Locale.forLanguageTag("zh-Hans-CN"),
            Locale.forLanguageTag("zh-Hans"),
            Locale.forLanguageTag("zh-CN"),
        )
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
