package cn.turingzy.ledger.data.repository.settings

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import cn.turingzy.ledger.model.settings.AnalyticsChart
import cn.turingzy.ledger.model.settings.AnalyticsChartPreferences
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.GeneralOptions
import cn.turingzy.ledger.model.settings.WalletAccountPreferences
import cn.turingzy.ledger.model.settings.currencyForLocale
import cn.turingzy.ledger.model.settings.reportingCurrencyCodes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.appPreferences by preferencesDataStore("app_preferences")

/**
 * 应用偏好设置数据仓库。
 *
 * 基于 Jetpack DataStore Preferences 管理应用的通用设置，如语言、主题以及主货币。
 *
 * 单独保存首次确认状态，首次使用时按系统地区预选汇总币种。
 */
@Singleton
class AppPreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val suggestCurrency: () -> String?,
) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.appPreferences, {
        val systemLocale = if (Build.VERSION.SDK_INT >= 33) context.getSystemService(LocaleManager::class.java)?.systemLocales?.get(0)
            else null
        currencyForLocale(systemLocale ?: context.resources.configuration.locales[0])
    })

    private val language = stringPreferencesKey("language")
    private val theme = stringPreferencesKey("theme")
    private val currency = stringPreferencesKey("primary_currency")
    private val currencyConfirmed = booleanPreferencesKey("reporting_currency_confirmed")
    private val chartOrder = stringPreferencesKey("analytics_chart_order")
    private val hiddenCharts = stringSetPreferencesKey("analytics_hidden_charts")
    private val expenseAccount = longPreferencesKey("wallet_expense_account")
    private val incomeAccount = longPreferencesKey("wallet_income_account")
    private val swappedColors = booleanPreferencesKey("swap_income_expense_colors")
    private val hapticFeedback = booleanPreferencesKey("haptic_feedback")
    private val copyWithCurrentTime = booleanPreferencesKey("copy_with_current_time")

    /** 响应式偏好包含语言、主题和汇总币种的确认状态。 */
    val preferences = dataStore.data.map { stored ->
        val confirmed = stored[currencyConfirmed] == true
        val selectedCurrency = if (confirmed) stored[currency] else {
            suggestCurrency()?.takeIf { it in reportingCurrencyCodes }
        }
        AppPreferences(
            language = stored[language] ?: "system",
            theme = stored[theme] ?: "light",
            primaryCurrency = selectedCurrency ?: "USD",
            reportingCurrencyConfirmed = confirmed,
            reportingCurrencySuggestion = selectedCurrency.takeUnless { confirmed },
            analyticsCharts = stored.readAnalyticsCharts(),
            walletAccounts = stored.readWalletAccounts(),
            generalOptions = stored.readGeneralOptions(),
        )
    }

    /** 估值只随汇总币种变化。 */
    internal val primaryCurrency = preferences.map { it.primaryCurrency }.distinctUntilChanged()

    /** 一次保存初始化选项，并固定汇总币种。 */
    suspend fun completeSetup(value: AppPreferences) {
        require(value.primaryCurrency in reportingCurrencyCodes)
        dataStore.edit {
            if (it[currencyConfirmed] != true) {
                it.updateLanguageAndTheme(value)
                it[currency] = value.primaryCurrency
                it[currencyConfirmed] = true
            }
        }
    }

    /**
     * 保存语言和主题设置，汇总币种由首次确认单独保存。
     *
     * @param value 待保存的偏好设置对象
     * @throws IllegalArgumentException 当语言或主题不受支持时抛出
     */
    suspend fun save(value: AppPreferences) {
        dataStore.edit { it.updateLanguageAndTheme(value) }
    }

    /** 在一次 DataStore 写入中更新排序或显示状态。 */
    internal suspend fun updateAnalyticsCharts(update: (AnalyticsChartPreferences) -> AnalyticsChartPreferences) {
        dataStore.edit { it.writeAnalyticsCharts(update(it.readAnalyticsCharts())) }
    }

    /** 原子更新优先账户，保留另一项选择。 */
    internal suspend fun updateWalletAccounts(update: (WalletAccountPreferences) -> WalletAccountPreferences) {
        dataStore.edit { it.writeWalletAccounts(update(it.readWalletAccounts())) }
    }

    /** 基于最新的磁盘状态更新单项偏好，保留并行提交的其他更改。 */
    internal suspend fun updateGeneralOptions(update: (GeneralOptions) -> GeneralOptions) {
        dataStore.edit { it.writeGeneralOptions(update(it.readGeneralOptions())) }
    }

    /** 读取常规偏好，未设置时使用默认值。 */
    private fun Preferences.readGeneralOptions() = GeneralOptions(
        swapIncomeExpenseColors = this[swappedColors] ?: false,
        hapticFeedback = this[hapticFeedback] ?: true,
        copyWithCurrentTime = this[copyWithCurrentTime] ?: false,
    )

    /** 写入常规偏好，保留其他设置。 */
    private fun MutablePreferences.writeGeneralOptions(value: GeneralOptions) {
        this[swappedColors] = value.swapIncomeExpenseColors
        this[hapticFeedback] = value.hapticFeedback
        this[copyWithCurrentTime] = value.copyWithCurrentTime
    }

    /** 缺少钱包偏好时不预选账户。 */
    private fun Preferences.readWalletAccounts() = WalletAccountPreferences(
        expenseAccountId = this[expenseAccount],
        incomeAccountId = this[incomeAccount],
    )

    /** 持久化账户 ID，清空选项时删除对应优先账户的键。 */
    private fun MutablePreferences.writeWalletAccounts(value: WalletAccountPreferences) {
        if (value.expenseAccountId == null) remove(expenseAccount) else this[expenseAccount] = value.expenseAccountId
        if (value.incomeAccountId == null) remove(incomeAccount) else this[incomeAccount] = value.incomeAccountId
    }

    /** 忽略本地偏好中无法识别的卡片 ID，并补齐缺失项。 */
    private fun Preferences.readAnalyticsCharts(): AnalyticsChartPreferences {
        val charts = AnalyticsChart.entries.associateBy { it.name }
        return AnalyticsChartPreferences(
            order = this[chartOrder].orEmpty().split(',').mapNotNull(charts::get),
            hidden = this[hiddenCharts].orEmpty().mapNotNull(charts::get).toSet(),
        ).normalized()
    }

    /** 顺序和显示状态分别保存，避免隐藏卡片时丢失位置。 */
    private fun MutablePreferences.writeAnalyticsCharts(value: AnalyticsChartPreferences) {
        this[chartOrder] = value.normalized().order.joinToString(",") { it.name }
        this[hiddenCharts] = value.hidden.map { it.name }.toSet()
    }

    private fun MutablePreferences.updateLanguageAndTheme(value: AppPreferences) {
        require(value.language in setOf("system", "zh", "en") && value.theme in setOf("system", "light", "dark"))
        this[language] = value.language
        this[theme] = value.theme
    }
}
