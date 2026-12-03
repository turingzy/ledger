package cn.turingzy.ledger.ui.feature.wallet

import app.cash.turbine.test
import cn.turingzy.ledger.data.repository.account.CardTemplateRepository
import cn.turingzy.ledger.data.repository.settings.SettingsDataRepository
import cn.turingzy.ledger.data.repository.currency.ExchangeRateRepository
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.data.repository.account.AccountRepository
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.category.CategoryWithIcon
import cn.turingzy.ledger.model.category.Icon
import cn.turingzy.ledger.model.transaction.Transaction
import cn.turingzy.ledger.model.transaction.TransactionDetail
import cn.turingzy.ledger.model.transaction.TransactionType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModelTest {

    private val settingsDataRepository: SettingsDataRepository = mockk()
    private val templateRepository: CardTemplateRepository = mockk()
    private val accountRepository: AccountRepository = mockk(relaxed = true)
    private val transactionRepository: cn.turingzy.ledger.data.repository.transaction.TransactionRepository = mockk()
    private val currencies = mockk<cn.turingzy.ledger.data.repository.currency.CurrencyRepository> {
        coEvery { selection } returns flowOf(cn.turingzy.ledger.data.repository.currency.CurrencySelection())
    }
    private val rates: ExchangeRateRepository = mockk(relaxed = true)
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: WalletViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        coEvery { transactionRepository.getTransactionsBetween(any(), any()) } returns flowOf(emptyList())
        coEvery { templateRepository.getTemplatesStream() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun createCardFaceWaitsForTheNewTemplateToReachThePicker() = runTest {
        val templates = MutableStateFlow(emptyList<CardTemplate>())
        val draft = CardTemplate(name = "新卡面", coverUri = "content://photos/card")
        coEvery { templateRepository.getTemplatesStream() } returns templates
        coEvery { accountRepository.getAccountsStream(includeCardDetails = true) } returns flowOf(emptyList())
        coEvery { transactionRepository.getTransactionsBetween(any(), any()) } returns emptyFlow()
        coEvery { settingsDataRepository.saveTemplate(draft) } returns 42L
        viewModel = WalletViewModel(accountRepository, templateRepository, testDispatcher, transactionRepository, currencies, settingsDataRepository, rates)

        val result = async { viewModel.createCardFace(draft) }
        testDispatcher.scheduler.runCurrent()
        assertFalse(result.isCompleted)

        templates.value = listOf(draft.copy(id = 42L, coverUri = "file:///card.png"))
        assertEquals(42L, result.await())
        coVerify(exactly = 1) { settingsDataRepository.saveTemplate(draft) }
        assertEquals(42L, viewModel.templates.value?.single()?.id)
    }

    @Test
    fun accountCardsAreAvailableWhileSummaryIsWaitingForTransactions() = runTest {
        val account = AccountWithTemplate(Account(id = 1L, name = "Cash", type = AccountType.WALLET))
        coEvery { accountRepository.getAccountsStream(includeCardDetails = true) } returns flowOf(listOf(account))
        coEvery { transactionRepository.getTransactionsBetween(any(), any()) } returns emptyFlow()
        viewModel = WalletViewModel(accountRepository, templateRepository, testDispatcher, transactionRepository, currencies, settingsDataRepository, rates)

        viewModel.uiState.test {
            assertEquals(WalletUiState.Loading, awaitItem())
            testDispatcher.scheduler.runCurrent()
            assertEquals(listOf(account), viewModel.accountCards.value)
            expectNoEvents()
        }
    }

    @Test
    fun uiState_initialSuccess_combinesRepositoryFlows() = runTest {
        val testAccounts = listOf(
            AccountWithTemplate(
                account = Account(
                    id = 1L,
                    name = "Cash",
                    type = AccountType.WALLET,
                    currentBalance = 50000L,
                ),
            ),
        )

        val account = testAccounts.single().account
        val expense = TransactionDetail(
            transaction = Transaction(
                id = 1L, type = TransactionType.EXPENSE, amount = 200L, accountId = account.id,
                categoryId = 1L, transactionTime = 1L,
            ),
            account = account,
            category = CategoryWithIcon(
                Category(1L, "餐饮", CategoryType.EXPENSE, 1L), Icon(1L, "food", "餐饮", "res://"),
            ),
        )
        val withoutAccount = expense.copy(
            transaction = expense.transaction.copy(id = 2L, amount = 300L, accountId = null, unassignedCurrency = "USD"),
            account = null,
        )
        coEvery { transactionRepository.getTransactionsBetween(any(), any()) } returns flowOf(listOf(expense, withoutAccount))

        val templates = listOf(CardTemplate(id = 42L, name = "自定义卡面", coverUri = "file:///card.png"))
        coEvery { templateRepository.getTemplatesStream() } returns flowOf(templates)
        coEvery { accountRepository.getAccountsStream(includeCardDetails = true) } returns flowOf(testAccounts)

        viewModel = WalletViewModel(accountRepository, templateRepository, testDispatcher, transactionRepository, currencies, settingsDataRepository, rates)

        viewModel.uiState.test {
            // First emission is Loading
            assertEquals(WalletUiState.Loading, awaitItem())

            testDispatcher.scheduler.advanceUntilIdle()

            val successItem = awaitItem()
            assertTrue(successItem is WalletUiState.Success)
            val success = successItem as WalletUiState.Success
            assertEquals(50000L, success.totals.assets)
            assertEquals(200L, success.totals.expense)
            assertTrue(success.amountsAvailable)
            assertEquals(1, success.accounts.size)
            assertEquals("Cash", success.accounts.first().account.name)
            assertEquals(templates, success.templates)
        }
    }

    @Test
    fun createAccount_delegatesToRepository() = runTest {
        coEvery { accountRepository.getAccountsStream(includeCardDetails = true) } returns flowOf(emptyList())

        viewModel = WalletViewModel(accountRepository, templateRepository, testDispatcher, transactionRepository, currencies, settingsDataRepository, rates)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.createAccount(
            Account(
                name = "Debit Card",
                type = AccountType.DEBIT,
                initialBalance = 100000L,
                currentBalance = 100000L,
                cardNumber = "1234",
                includeInTotal = false,
                currency = "USD",
                templateId = 42L,
            ),
        )

        testDispatcher.scheduler.advanceUntilIdle()

        coVerify {
            accountRepository.createAccount(
                match {
                    it.name == "Debit Card" &&
                        it.type == AccountType.DEBIT &&
                        it.initialBalance == 100000L &&
                        it.currentBalance == 100000L &&
                        it.cardNumber == "1234" &&
                        !it.includeInTotal &&
                        it.currency == "USD" &&
                        it.templateId == 42L
                },
            )
        }
    }

    @Test
    fun deleteAccount_delegatesToRepository() = runTest {
        coEvery { accountRepository.getAccountsStream(includeCardDetails = true) } returns flowOf(emptyList())

        viewModel = WalletViewModel(accountRepository, templateRepository, testDispatcher, transactionRepository, currencies, settingsDataRepository, rates)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.deleteAccount(accountId = 10L)

        testDispatcher.scheduler.advanceUntilIdle()

        coVerify {
            accountRepository.deleteAccount(10L)
        }
    }
    @Test
    fun updateAccountInfoUsesMetadataSaveInsteadOfBalanceAdjustment() = runTest {
        coEvery { accountRepository.getAccountsStream(includeCardDetails = true) } returns flowOf(emptyList())
        viewModel = WalletViewModel(accountRepository, templateRepository, testDispatcher, transactionRepository, currencies, settingsDataRepository, rates)
        val edited = Account(id = 10L, name = "新名称", type = AccountType.DEBIT, currentBalance = 500L)

        viewModel.updateAccountInfo(edited)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 1) { accountRepository.updateAccountInfo(edited) }
        coVerify(exactly = 0) { accountRepository.adjustBalance(any(), any()) }
    }

}
