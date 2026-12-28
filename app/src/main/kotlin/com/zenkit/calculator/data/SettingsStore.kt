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

    /** 单位换算上次选择的单位对（categoryId -> fromId to toId）。 */
    fun loadUnitSelection(categoryId: String): Pair<String, String>? = null
    fun saveUnitSelection(categoryId: String, fromId: String, toId: String) {}

    /** 房贷计算上次输入的金额（万元）、年利率（%）与年限（年）。 */
    fun loadMortgageInputs(): Triple<String, String, String>? = null
    fun saveMortgageInputs(amount: String, rate: String, years: String) {}

    /** 汇率换算上次选择的币种对。 */
    fun loadFxPair(): Pair<String, String>? = null
    fun saveFxPair(fromCode: String, toCode: String) {}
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

    override fun loadUnitSelection(categoryId: String): Pair<String, String>? {
        val from = prefs.getString("unit_from_$categoryId", null) ?: return null
        val to = prefs.getString("unit_to_$categoryId", null) ?: return null
        return from to to
    }

    override fun saveUnitSelection(categoryId: String, fromId: String, toId: String) {
        prefs.edit()
            .putString("unit_from_$categoryId", fromId)
            .putString("unit_to_$categoryId", toId)
            .apply()
    }

    override fun loadMortgageInputs(): Triple<String, String, String>? {
        val amount = prefs.getString(KEY_MORTGAGE_AMOUNT, null) ?: return null
        val rate = prefs.getString(KEY_MORTGAGE_RATE, null) ?: return null
        val years = prefs.getString(KEY_MORTGAGE_YEARS, null) ?: return null
        return Triple(amount, rate, years)
    }

    override fun saveMortgageInputs(amount: String, rate: String, years: String) {
        prefs.edit()
            .putString(KEY_MORTGAGE_AMOUNT, amount)
            .putString(KEY_MORTGAGE_RATE, rate)
            .putString(KEY_MORTGAGE_YEARS, years)
            .apply()
    }

    override fun loadFxPair(): Pair<String, String>? {
        val from = prefs.getString(KEY_FX_FROM, null) ?: return null
        val to = prefs.getString(KEY_FX_TO, null) ?: return null
        return from to to
    }

    override fun saveFxPair(fromCode: String, toCode: String) {
        prefs.edit()
            .putString(KEY_FX_FROM, fromCode)
            .putString(KEY_FX_TO, toCode)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "calculator_settings"
        private const val KEY_VOICE = "voice_enabled"
        private const val KEY_FX_RATES = "fx_rates"
        private const val KEY_FX_UPDATED_AT = "fx_updated_at"
        private const val KEY_MORTGAGE_AMOUNT = "mortgage_amount"
        private const val KEY_MORTGAGE_RATE = "mortgage_rate"
        private const val KEY_MORTGAGE_YEARS = "mortgage_years"
        private const val KEY_FX_FROM = "fx_from"
        private const val KEY_FX_TO = "fx_to"
    }
}

/** 测试与预览用内存实现。 */
class InMemorySettingsStore(
    private var voiceEnabled: Boolean = false,
    private var exchangeTable: ExchangeRateTable? = null,
) : SettingsStore {
    private val unitSelections = mutableMapOf<String, Pair<String, String>>()
    private var mortgageInputs: Triple<String, String, String>? = null
    private var fxPair: Pair<String, String>? = null

    override fun isVoiceEnabled(): Boolean = voiceEnabled
    override fun setVoiceEnabled(enabled: Boolean) {
        voiceEnabled = enabled
    }

    override fun loadExchangeTable(): ExchangeRateTable? = exchangeTable
    override fun saveExchangeTable(table: ExchangeRateTable) {
        exchangeTable = table
    }

    override fun loadUnitSelection(categoryId: String): Pair<String, String>? = unitSelections[categoryId]
    override fun saveUnitSelection(categoryId: String, fromId: String, toId: String) {
        unitSelections[categoryId] = fromId to toId
    }

    override fun loadMortgageInputs(): Triple<String, String, String>? = mortgageInputs
    override fun saveMortgageInputs(amount: String, rate: String, years: String) {
        mortgageInputs = Triple(amount, rate, years)
    }

    override fun loadFxPair(): Pair<String, String>? = fxPair
    override fun saveFxPair(fromCode: String, toCode: String) {
        fxPair = fromCode to toCode
    }
}
