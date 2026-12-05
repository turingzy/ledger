package cn.turingzy.ledger.data.repository.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cn.turingzy.ledger.model.settings.AnalyticsChart
import cn.turingzy.ledger.model.settings.AnalyticsChartPreferences
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.GeneralOptions
import cn.turingzy.ledger.model.settings.WalletAccountPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppPreferencesRepositoryTest {
    @get:Rule val directory = TemporaryFolder()

    @Test fun newLedgerRequiresConfirmationAndKeepsTheFirstSelection() = runTest {
        val repository = AppPreferencesRepository(store(backgroundScope)) { "CNY" }

        val initial = repository.preferences.first()
        assertFalse(initial.reportingCurrencyConfirmed)
        assertEquals("CNY", initial.reportingCurrencySuggestion)
        assertEquals("light", initial.theme)
        assertEquals("system", initial.language)

        repository.completeSetup(AppPreferences(language = "en", theme = "dark", primaryCurrency = "GBP"))
        repository.completeSetup(AppPreferences(primaryCurrency = "EUR"))

        val saved = repository.preferences.first()
        assertTrue(saved.reportingCurrencyConfirmed)
        assertNull(saved.reportingCurrencySuggestion)
        assertEquals("GBP", saved.primaryCurrency)
        assertEquals("en", saved.language)
        assertEquals("dark", saved.theme)

        repository.save(saved.copy(language = "zh", theme = "light", primaryCurrency = "JPY"))
        val updated = repository.preferences.first()
        assertEquals("GBP", updated.primaryCurrency)
        assertEquals("zh", updated.language)
        assertEquals("light", updated.theme)
    }

    @Test fun aPreviouslySavedCurrencyIsSuggestedUntilTheUserConfirms() = runTest {
        val store = store(backgroundScope)
        store.edit { it[stringPreferencesKey("primary_currency")] = "JPY" }
        val repository = AppPreferencesRepository(store) { "CNY" }
        val initial = repository.preferences.first()
        assertFalse(initial.reportingCurrencyConfirmed)
        assertEquals("JPY", initial.reportingCurrencySuggestion)

        repository.completeSetup(initial.copy(primaryCurrency = "GBP"))

        val saved = repository.preferences.first()
        assertTrue(saved.reportingCurrencyConfirmed)
        assertEquals("GBP", saved.primaryCurrency)
    }

    @Test fun missingRegionLeavesTheFirstUseSelectionEmpty() = runTest {
        val repository = AppPreferencesRepository(store(backgroundScope)) { null }
        val initial = repository.preferences.first()
        assertFalse(initial.reportingCurrencyConfirmed)
        assertNull(initial.reportingCurrencySuggestion)
    }

    @Test fun chartOrderSurvivesVisibilityChangesAndOlderSettingsRestores() = runTest {
        val repository = AppPreferencesRepository(store(backgroundScope)) { "CNY" }
        val chart = AnalyticsChart.MONTHLY_CASHFLOW
        val order = listOf(chart) + (AnalyticsChart.entries - chart)
        val initial = repository.preferences.first()
        assertEquals(AnalyticsChartPreferences(), initial.analyticsCharts)

        repository.updateAnalyticsCharts { it.copy(order = order) }
        repository.updateAnalyticsCharts { it.copy(hidden = setOf(chart)) }
        repository.save(initial.copy(theme = "dark"))
        repository.restore(AppPreferences(language = "en"), walletAccounts = null)

        val saved = repository.preferences.first()
        assertEquals(AnalyticsChartPreferences(order, setOf(chart)), saved.analyticsCharts)
        repository.updateAnalyticsCharts { it.copy(hidden = emptySet()) }
        assertEquals(AnalyticsChartPreferences(order), repository.preferences.first().analyticsCharts)

        repository.restore(saved, walletAccounts = null)
        assertEquals(saved.analyticsCharts, repository.preferences.first().analyticsCharts)
    }

    @Test fun walletOrderAndPreferredAccountsAreSavedIndependently() = runTest {
        val repository = AppPreferencesRepository(store(backgroundScope)) { "CNY" }
        val order = listOf(2L, 1L)
        val wallet = WalletAccountPreferences(order, expenseAccountId = 2, incomeAccountId = 1)
        assertEquals(WalletAccountPreferences(), repository.preferences.first().walletAccounts)

        repository.updateWalletAccounts { it.copy(order = order) }
        repository.updateWalletAccounts { it.copy(expenseAccountId = 2) }
        repository.updateWalletAccounts { it.copy(incomeAccountId = 1) }
        repository.restore(AppPreferences(language = "en"), walletAccounts = null)
        assertEquals(wallet, repository.preferences.first().walletAccounts)

        repository.updateWalletAccounts { it.copy(expenseAccountId = null) }
        assertEquals(wallet.copy(expenseAccountId = null), repository.preferences.first().walletAccounts)
        repository.restore(null, walletAccounts = WalletAccountPreferences())
        assertEquals(WalletAccountPreferences(), repository.preferences.first().walletAccounts)
        repository.restore(AppPreferences(), walletAccounts = wallet)
        assertEquals(wallet, repository.preferences.first().walletAccounts)
    }

    @Test fun generalOptionsAreSavedIndependentlyAndRestoredWithSettings() = runTest {
        val repository = AppPreferencesRepository(store(backgroundScope)) { "CNY" }
        assertEquals(GeneralOptions(), repository.preferences.first().generalOptions)

        val order = listOf("WALLET", "SETTINGS", "BILL", "ANALYTICS")
        repository.updateGeneralOptions { it.copy(swapIncomeExpenseColors = true) }
        repository.updateGeneralOptions { it.copy(hapticFeedback = false) }
        repository.updateGeneralOptions { it.copy(copyWithCurrentTime = true) }
        repository.updateGeneralOptions { it.copy(navigationOrder = order) }
        val saved = repository.preferences.first()
        val expected = GeneralOptions(true, false, true, order)
        assertEquals(expected, saved.generalOptions)

        repository.restore(AppPreferences(language = "en"), walletAccounts = null)
        assertEquals(expected, repository.preferences.first().generalOptions)
        repository.updateGeneralOptions { GeneralOptions() }
        repository.restore(saved, walletAccounts = null)
        assertEquals(expected, repository.preferences.first().generalOptions)
    }

    @Test fun historicalCurrencyIsOnlyRetainedForAnAlreadyConfirmedLedger() = runTest {
        val store = store(backgroundScope)
        store.edit { it[stringPreferencesKey("primary_currency")] = "DEM" }
        val repository = AppPreferencesRepository(store) { "EUR" }

        assertEquals("EUR", repository.preferences.first().reportingCurrencySuggestion)
        val rejected = runCatching { repository.completeSetup(AppPreferences(primaryCurrency = "DEM")) }
        assertTrue(rejected.exceptionOrNull() is IllegalArgumentException)
        assertFalse(repository.preferences.first().reportingCurrencyConfirmed)

        store.edit { it[booleanPreferencesKey("reporting_currency_confirmed")] = true }
        val existing = repository.preferences.first()
        assertTrue(existing.reportingCurrencyConfirmed)
        assertEquals("DEM", existing.primaryCurrency)
        assertNull(existing.reportingCurrencySuggestion)
    }

    private fun store(scope: CoroutineScope) =
        PreferenceDataStoreFactory.create(scope = scope) { directory.root.resolve("app.preferences_pb") }
}
