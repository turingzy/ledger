package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.data.database.dao.AccountDao
import cn.turingzy.ledger.data.database.entity.AccountEntity
import cn.turingzy.ledger.data.database.entity.PopulatedAccount
import cn.turingzy.ledger.data.repository.currency.ExchangeRateRepository
import cn.turingzy.ledger.data.repository.currency.MoneyValuation
import cn.turingzy.ledger.data.repository.settings.AppPreferencesRepository
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.BankCardDetails
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.verify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultAccountRepositoryTest {

    private val accountDao: AccountDao = mockk(relaxed = true)
    private val cardCipher: BankCardDetailsCipher = mockk()
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: DefaultAccountRepository

    @Before
    fun setup() {
        repository = DefaultAccountRepository(
            accountDao = accountDao,
            cardCipher = cardCipher,
            templates = mockk(relaxed = true),
            ioDispatcher = testDispatcher,
            preferences = mockk(relaxed = true), valuation = mockk(relaxed = true), rates = mockk(relaxed = true),
        )
    }

    @Test
    fun walletSnapshotIncludesLocalCardNumbersWithoutChangingOtherAccountReaders() = runTest(testDispatcher) {
        val first = BankCardDetails(number = "4111111111111111")
        val second = BankCardDetails(number = "6222000012345678")
        every { accountDao.getPopulatedAccounts() } returns flowOf(listOf(
            PopulatedAccount(AccountEntity(1L, "Debit", AccountType.DEBIT, cardNumber = "1111", encryptedCardDetails = "first"), null),
            PopulatedAccount(AccountEntity(2L, "Credit", AccountType.CREDIT, cardNumber = "5678", encryptedCardDetails = "second"), null),
        ))
        every { cardCipher.decrypt("first") } returns first
        every { cardCipher.decrypt("second") } returns second
        val templates = mockk<CardTemplateRepository>()
        every { templates.getTemplatesStream() } returns flowOf(emptyList())
        val preferences = mockk<AppPreferencesRepository>()
        every { preferences.primaryCurrency } returns flowOf("CNY")
        val valuation = mockk<MoneyValuation>()
        coEvery { valuation.accounts(any(), "CNY") } answers { firstArg() }
        val rates = mockk<ExchangeRateRepository>()
        every { rates.changes } returns MutableStateFlow(0L)
        val walletRepository = DefaultAccountRepository(
            accountDao, preferences, valuation, rates, testDispatcher, cardCipher, templates,
        )

        assertEquals(listOf(null, null), walletRepository.getAccountsStream().first().map { it.account.cardDetails })
        verify(exactly = 0) { cardCipher.decrypt(any()) }
        assertEquals(
            listOf(first, second),
            walletRepository.getWalletAccountsStream().first().map { it.account.cardDetails },
        )
        assertEquals(first, walletRepository.getAccountDetails(1L).first()?.account?.cardDetails)
    }

    @Test
    fun createAccount_withInitialBalanceAndZeroCurrent_setsCurrentToInitial() = runTest(testDispatcher) {
        val account = Account(
            name = "Salary Card",
            type = AccountType.DEBIT,
            initialBalance = 100000L,
            currentBalance = 0L,
        )
        coEvery { accountDao.insertAccount(any()) } returns 1L

        val id = repository.createAccount(account)

        assertEquals(1L, id)
        coVerify {
            accountDao.insertAccount(
                match { it.currentBalance == 100000L && it.initialBalance == 100000L },
            )
        }
    }

    @Test
    fun deleteAccount_softDeletesInDao() = runTest(testDispatcher) {
        coEvery { accountDao.softDeleteAccount(5L) } returns 1

        repository.deleteAccount(5L)

        coVerify {
            accountDao.softDeleteAccount(5L)
        }
    }
    @Test
    fun detailEditsAndTotalSwitchUseIndependentWrites() = runTest(testDispatcher) {
        val account = Account(
            id = 10L, name = "工资卡", type = AccountType.DEBIT, templateId = 42L,
            cardNumber = "1111", cardDetails = BankCardDetails(number = "4111111111111111"),
        )
        coEvery { accountDao.updateAccountDetails(10L, "工资卡", 42L, false, "1111", null) } returns 1
        coEvery { accountDao.setAccountIncludedInTotal(10L, false) } returns 1

        repository.updateAccountDetails(account, cardNumberChanged = false)
        repository.setAccountIncludedInTotal(10L, false)

        coVerify(exactly = 1) { accountDao.updateAccountDetails(10L, "工资卡", 42L, false, "1111", null) }
        coVerify(exactly = 1) { accountDao.setAccountIncludedInTotal(10L, false) }
        coVerify(exactly = 0) { accountDao.updateAccount(any()) }
        verify(exactly = 0) { cardCipher.encrypt(any()) }
    }

    @Test
    fun detailCardNumberEditsSaveEncryptedNumberAndTail() = runTest(testDispatcher) {
        val details = BankCardDetails(number = "4111111111111111")
        val account = Account(id = 10L, name = "工资卡", type = AccountType.DEBIT, cardNumber = "1111", cardDetails = details)
        every { cardCipher.encrypt(details) } returns "ciphertext"
        coEvery { accountDao.updateAccountDetails(10L, "工资卡", null, true, "1111", "ciphertext") } returns 1

        repository.updateAccountDetails(account, cardNumberChanged = true)

        coVerify(exactly = 1) { accountDao.updateAccountDetails(10L, "工资卡", null, true, "1111", "ciphertext") }
    }

    @Test
    fun createAccountWritesCardDetailsAsEncryptedData() = runTest(testDispatcher) {
        val details = BankCardDetails(number = "4111111111111111")
        every { cardCipher.encrypt(details) } returns "ciphertext"
        repository.createAccount(Account(name = "银行卡", type = AccountType.DEBIT, cardNumber = "1111", cardDetails = details))
        coVerify { accountDao.insertAccount(match { it.cardNumber == "1111" && it.encryptedCardDetails == "ciphertext" }) }
    }
}
