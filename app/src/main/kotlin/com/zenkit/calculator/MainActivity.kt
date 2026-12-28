package com.zenkit.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenkit.calculator.data.AndroidSpeechAnnouncer
import com.zenkit.calculator.data.CalculatorDatabase
import com.zenkit.calculator.data.OpenErApiExchangeRateFetcher
import com.zenkit.calculator.data.RoomHistoryStore
import com.zenkit.calculator.data.SharedPreferencesSettingsStore
import com.zenkit.calculator.ui.CalculatorApp
import com.zenkit.calculator.ui.CalculatorViewModel
import com.zenkit.common.designsystem.ZenKitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = RoomHistoryStore(CalculatorDatabase.getInstance(applicationContext).historyDao())
        val settingsStore = SharedPreferencesSettingsStore(applicationContext)
        val rateFetcher = OpenErApiExchangeRateFetcher()
        val speech = AndroidSpeechAnnouncer(applicationContext)
        setContent {
            ZenKitTheme(darkTheme = isSystemInDarkTheme()) {
                val viewModel: CalculatorViewModel = viewModel(
                    factory = CalculatorViewModel.factory(store, settingsStore, rateFetcher, speech),
                )
                CalculatorApp(viewModel)
            }
        }
    }
}
