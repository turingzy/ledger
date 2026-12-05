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
 * 单独保存首次确认状态，旧版记录的币种可用于预选。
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
    private val walletOrder = stringPreferencesKey("wallet_account_order")
    private val expenseAccount = longPreferencesKey("wallet_expense_account")
    private val incomeAccount = longPreferencesKey("wallet_income_account")
    private val swappedColors = booleanPreferencesKey("swap_income_expense_colors")
    private val hapticFeedback = booleanPreferencesKey("haptic_feedback")
    private val copyWithCurrentTime = booleanPreferencesKey("copy_with_current_time")
    private val navigationOrder = stringPreferencesKey("navigation_order")

    /** 响应式偏好包含语言、主题和汇总币种的确认状态。 */
    val preferences = dataStore.data.map { stored ->
        val savedCurrency = stored[currency]
        val confirmed = stored[currencyConfirmed] == true
        val selectedCurrency = if (confirmed) savedCurrency else {
            savedCurrency?.takeIf { it in reportingCurrencyCodes }
                ?: suggestCurrency()?.takeIf { it in reportingCurrencyCodes }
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

    /** 估值只随汇总币种变化，界面排序与默认账户的变化无需重新估值。 */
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

    /** 恢复应用偏好，钱包账户 ID 由恢复流程按账本范围单独提供。 */
    suspend fun restore(value: AppPreferences?, walletAccounts: WalletAccountPreferences?) {
        dataStore.edit { stored ->
            value?.let { stored.updateLanguageAndTheme(it) }
            value?.analyticsCharts?.let { stored.writeAnalyticsCharts(it) }
            value?.generalOptions?.let { stored.writeGeneralOptions(it) }
            walletAccounts?.let { stored.writeWalletAccounts(it) }
        }
    }

    /** 在一次 DataStore 写入中更新排序或显示状态。 */
    internal suspend fun updateAnalyticsCharts(update: (AnalyticsChartPreferences) -> AnalyticsChartPreferences) {
        dataStore.edit { it.writeAnalyticsCharts(update(it.readAnalyticsCharts())) }
    }

    /** 原子更新账户排序或某个优先账户，保留同一设置页上的其他选择。 */
    internal suspend fun updateWalletAccounts(update: (WalletAccountPreferences) -> WalletAccountPreferences) {
        dataStore.edit { it.writeWalletAccounts(update(it.readWalletAccounts())) }
    }

    /** 基于最新的磁盘状态更新单项偏好，保留并行提交的其他更改。 */
    internal suspend fun updateGeneralOptions(update: (GeneralOptions) -> GeneralOptions) {
        dataStore.edit { it.writeGeneralOptions(update(it.readGeneralOptions())) }
    }

    /** 旧配置沿用原配色、震动行为、复制时间和导航顺序。 */
    private fun Preferences.readGeneralOptions() = GeneralOptions(
        swapIncomeExpenseColors = this[swappedColors] ?: false,
        hapticFeedback = this[hapticFeedback] ?: true,
        copyWithCurrentTime = this[copyWithCurrentTime] ?: false,
        navigationOrder = this[navigationOrder].orEmpty().split(',').filter(String::isNotBlank).distinct(),
    )

    /** 将常规选项和导航顺序写入同一份应用偏好。 */
    private fun MutablePreferences.writeGeneralOptions(value: GeneralOptions) {
        this[swappedColors] = value.swapIncomeExpenseColors
        this[hapticFeedback] = value.hapticFeedback
        this[copyWithCurrentTime] = value.copyWithCurrentTime
        this[navigationOrder] = value.navigationOrder.distinct().joinToString(",")
    }

    /** 缺少账户偏好时使用原有列表顺序，优先账户为空。 */
    private fun Preferences.readWalletAccounts() = WalletAccountPreferences(
        order = this[walletOrder].orEmpty().split(',').mapNotNull(String::toLongOrNull).distinct(),
        expenseAccountId = this[expenseAccount],
        incomeAccountId = this[incomeAccount],
    )

    /** 持久化账户 ID，清空选项时删除对应优先账户的键。 */
    private fun MutablePreferences.writeWalletAccounts(value: WalletAccountPreferences) {
        this[walletOrder] = value.order.distinct().joinToString(",")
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
