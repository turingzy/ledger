package cn.turingzy.ledger.data.repository.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cn.turingzy.ledger.model.settings.AppPreferences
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
