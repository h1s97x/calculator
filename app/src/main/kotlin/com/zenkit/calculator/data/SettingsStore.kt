package com.zenkit.calculator.data

import android.content.Context
import com.zenkit.calculator.domain.ExchangeRateTable

/**
 * 本地设置与汇率缓存持久化。语音开关与汇率表都只存在本机。
 */
interface SettingsStore {
    fun isVoiceEnabled(): Boolean
    fun setVoiceEnabled(enabled: Boolean)
    fun loadExchangeTable(): ExchangeRateTable?
    fun saveExchangeTable(table: ExchangeRateTable)
}

class SharedPreferencesSettingsStore(context: Context) : SettingsStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun isVoiceEnabled(): Boolean = prefs.getBoolean(KEY_VOICE, false)

    override fun setVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE, enabled).apply()
    }

    override fun loadExchangeTable(): ExchangeRateTable? {
        val raw = prefs.getString(KEY_FX_RATES, null) ?: return null
        val updatedAt = prefs.getLong(KEY_FX_UPDATED_AT, 0L)
        return ExchangeRateTable.parseOrDefault(raw, updatedAt)
    }

    override fun saveExchangeTable(table: ExchangeRateTable) {
        prefs.edit()
            .putString(KEY_FX_RATES, table.serialize())
            .putLong(KEY_FX_UPDATED_AT, table.updatedAt)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "calculator_settings"
        private const val KEY_VOICE = "voice_enabled"
        private const val KEY_FX_RATES = "fx_rates"
        private const val KEY_FX_UPDATED_AT = "fx_updated_at"
    }
}

/** 测试与预览用内存实现。 */
class InMemorySettingsStore(
    private var voiceEnabled: Boolean = false,
    private var exchangeTable: ExchangeRateTable? = null,
) : SettingsStore {
    override fun isVoiceEnabled(): Boolean = voiceEnabled
    override fun setVoiceEnabled(enabled: Boolean) {
        voiceEnabled = enabled
    }

    override fun loadExchangeTable(): ExchangeRateTable? = exchangeTable
    override fun saveExchangeTable(table: ExchangeRateTable) {
        exchangeTable = table
    }
}
