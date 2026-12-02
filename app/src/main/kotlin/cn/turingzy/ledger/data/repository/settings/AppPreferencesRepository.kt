package cn.turingzy.ledger.data.repository.settings

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.currencyForLocale
import cn.turingzy.ledger.model.settings.reportingCurrencyCodes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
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
        )
    }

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

    private fun MutablePreferences.updateLanguageAndTheme(value: AppPreferences) {
        require(value.language in setOf("system", "zh", "en") && value.theme in setOf("system", "light", "dark"))
        this[language] = value.language
        this[theme] = value.theme
    }
}
