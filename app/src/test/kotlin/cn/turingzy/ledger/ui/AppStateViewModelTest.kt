package cn.turingzy.ledger.ui

import cn.turingzy.ledger.data.repository.account.AccountRepository
import cn.turingzy.ledger.data.repository.settings.AppPreferencesRepository
import cn.turingzy.ledger.data.repository.currency.ExchangeRateRepository
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.settings.AppPreferences
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class AppStateViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val preferences: AppPreferencesRepository = mockk(relaxed = true) {
        every { this@mockk.preferences } returns flowOf(AppPreferences(primaryCurrency = "CNY"))
    }
    private val accounts: AccountRepository = mockk(relaxed = true) {
        every { getAccountsStream() } returns flowOf(emptyList())
    }
    private val rates: ExchangeRateRepository = mockk(relaxed = true)
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun cleanup() { Dispatchers.resetMain() }

    @Test fun foregroundRefreshIncludesTheAccountAndReportingCurrencies() = runTest {
        every { accounts.getAccountsStream() } returns flowOf(
            listOf(AccountWithTemplate(Account(name = "Dollar cash", type = AccountType.WALLET, currency = "USD")))
        )
        coEvery { rates.prepare(any(), any(), refresh = true) } coAnswers { delay(100) }
        val model = AppStateViewModel(preferences, accounts, rates)
        model.refreshRates()
        model.refreshRates()
        advanceUntilIdle()

        coVerify(exactly = 1) { rates.prepare(any(), setOf("USD", "CNY"), refresh = true) }
        assertFalse(model.busy.value)
    }

    @Test fun generalSettingsCanBeSavedWithoutCreatingAnAccount() = runTest {
        val model = AppStateViewModel(preferences, accounts, rates)
        val settings = AppPreferences(language = "en", theme = "dark", primaryCurrency = "CNY")
        model.save(settings)
        model.save(settings)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.save(settings) }
        coVerify(exactly = 0) { preferences.completeSetup(any()) }
        coVerify(exactly = 0) { accounts.createAccount(any()) }
        assertFalse(model.busy.value)
    }

    @Test fun firstUseSavesAllThreePreferencesThroughTheDedicatedWrite() = runTest {
        val model = AppStateViewModel(preferences, accounts, rates)
        val setup = AppPreferences(language = "en", theme = "dark", primaryCurrency = "JPY")
        model.completeSetup(setup)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.completeSetup(setup) }
        coVerify(exactly = 0) { preferences.save(any()) }
        coVerify(exactly = 0) { accounts.createAccount(any()) }
    }

    @Test fun themeSaveKeepsTheSettingsControlsVisuallyEnabled() = runTest {
        val model = AppStateViewModel(preferences, accounts, rates)
        val subscription = backgroundScope.launch { model.preferences.collect {} }
        runCurrent()
        val current = requireNotNull(model.preferences.value)
        val target = current.copy(theme = "dark")
        val persisted = CompletableDeferred<Unit>()
        coEvery { preferences.save(target) } coAnswers { persisted.await() }

        model.save(target)
        runCurrent()
        assertFalse(model.busy.value)
        model.save(target)
        persisted.complete(Unit)
        runCurrent()

        coVerify(exactly = 1) { preferences.save(target) }
        assertFalse(model.busy.value)
        subscription.cancel()
    }

    @Test fun failedPreferenceSaveCanBeRetried() = runTest {
        val model = AppStateViewModel(preferences, accounts, rates)
        val settings = AppPreferences(primaryCurrency = "USD")
        coEvery { preferences.save(any()) } throws java.io.IOException("write failure")
        model.save(settings)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("write failure", model.message.value)
        assertFalse(model.busy.value)
        coEvery { preferences.save(any()) } returns Unit
        model.save(settings)
        dispatcher.scheduler.advanceUntilIdle()
        coVerify(exactly = 2) { preferences.save(settings) }
        assertNull(model.message.value)
    }
}
