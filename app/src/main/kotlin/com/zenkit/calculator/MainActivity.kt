package com.zenkit.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.ViewModelProvider
import com.zenkit.calculator.data.AndroidSpeechAnnouncer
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
        val store = RoomHistoryStore(CalculatorDatabase.getInstance(applicationContext).historyDao())
        val settingsStore = SharedPreferencesSettingsStore(applicationContext)
        val rateFetcher = OpenErApiExchangeRateFetcher()
        val speech = AndroidSpeechAnnouncer(applicationContext)
        viewModel = ViewModelProvider(
            this,
            CalculatorViewModel.factory(store, settingsStore, rateFetcher, speech),
        )[CalculatorViewModel::class.java]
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
