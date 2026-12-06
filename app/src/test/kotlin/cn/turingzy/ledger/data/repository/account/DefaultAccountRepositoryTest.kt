package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.data.database.dao.AccountDao
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.BankCardDetails
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.verify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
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
        val details = BankCardDetails(number = "4111111111111111", securityCode = "123")
        every { cardCipher.encrypt(details) } returns "ciphertext"
        repository.createAccount(Account(name = "银行卡", type = AccountType.DEBIT, cardNumber = "1111", cardDetails = details))
        coVerify { accountDao.insertAccount(match { it.cardNumber == "1111" && it.encryptedCardDetails == "ciphertext" }) }
    }

    @Test
    fun oldCardDetailsKeepTheCardNumberWhenExpiryIsPresent() {
        val stored = """{"number":"4111111111111111","expiry":"08/29","securityCode":"123"}"""
        val details = Json.decodeFromString<BankCardDetails>(stored)

        assertEquals("4111111111111111", details.number)
        assertEquals("123", details.securityCode)
        assertEquals("""{"number":"4111111111111111","securityCode":"123"}""", Json.encodeToString(details))
    }
}

