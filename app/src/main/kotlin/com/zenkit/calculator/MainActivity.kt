package com.zenkit.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.calculator.data.AndroidSpeechAnnouncer
import com.zenkit.calculator.data.AndroidTextClipboard
import com.zenkit.calculator.data.CalculatorDatabase
import com.zenkit.calculator.data.OpenErApiExchangeRateFetcher
import com.zenkit.calculator.data.RoomHistoryStore
import com.zenkit.calculator.data.SharedPreferencesSettingsStore
import com.zenkit.calculator.ui.CalculatorApp
import com.zenkit.calculator.ui.CalculatorViewModel
import com.zenkit.calculator.ui.theme.CalculatorTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: CalculatorViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 依赖在 ViewModel 真正创建时才构建：配置变更（深色模式 / 字体 / 语言）重建 Activity 时
        // ViewModel 会存活复用，避免再次创建 AndroidSpeechAnnouncer 导致 TTS 服务连接泄漏。
        val factory = viewModelFactory {
            initializer {
                val appContext = applicationContext
                CalculatorViewModel(
                    store = RoomHistoryStore(CalculatorDatabase.getInstance(appContext).historyDao()),
                    settingsStore = SharedPreferencesSettingsStore(appContext),
                    rateFetcher = OpenErApiExchangeRateFetcher(),
                    speech = AndroidSpeechAnnouncer(appContext),
                    clipboard = AndroidTextClipboard(appContext),
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
        viewModel = ViewModelProvider(this, factory)[CalculatorViewModel::class.java]
        setContent {
            CalculatorTheme(darkTheme = isSystemInDarkTheme()) {
                CalculatorApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从系统语音设置安装语音包回来后，重新检测中文语音是否可用。
        viewModel.refreshSpeechStatus()
    }
}
