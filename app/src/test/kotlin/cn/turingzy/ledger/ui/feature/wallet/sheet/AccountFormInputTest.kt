package cn.turingzy.ledger.ui.feature.wallet.sheet

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.BankCardDetails
import cn.turingzy.ledger.model.account.CardTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountFormInputTest {
    @Test
    fun creditCardOpeningBalancePreservesItsSign() {
        val input = AccountFormInput(name = "信用卡", type = AccountType.CREDIT, balance = "-123.45")
        val account = checkNotNull(input.toAccountOrNull(emptyList()))
        assertEquals(-12345L, account.initialBalance)
        assertEquals(-12345L, account.currentBalance)
    }

    @Test
    fun detailEditsRequireThirteenToNineteenDigitsAndCanKeepAnExistingTail() {
        val original = Account(name = "工资卡", type = AccountType.DEBIT, cardNumber = "1234")
        val input = AccountFormInput(name = original.name)
        assertTrue(input.copy(cardNumber = "1234").cardNumberValidForDetails(original))
        assertFalse(input.copy(cardNumber = "5678").cardNumberValidForDetails(original))
        assertFalse(input.copy(cardNumber = "1".repeat(12)).cardNumberValidForDetails(original))
        assertFalse(input.copy(cardNumber = "1".repeat(20)).cardNumberValidForDetails(original))
        for (length in 13..19) {
            assertTrue(input.copy(cardNumber = "1".repeat(length)).cardNumberValidForDetails(original))
        }
    }

    @Test
    fun formPreservesRealAccountFieldsAndInitializesCurrentBalance() {
        val template = CardTemplate(id = 42L, name = "自定义卡面", coverUri = "file:///card.png")
        val account = checkNotNull(
            AccountFormInput(
                name = " 工资卡 ",
                type = AccountType.DEBIT,
                balance = "1234.56",
                cardNumber = "4111 1111 1111 1111",
                currency = " usd ",
                templateId = template.id,
                includeInTotal = false,
                cardExpiry = "08/29",
            ).toAccountOrNull(listOf(template)),
        )
        assertEquals("工资卡", account.name)
        assertEquals(123456L, account.initialBalance)
        assertEquals(account.initialBalance, account.currentBalance)
        assertEquals("1111", account.cardNumber)
        assertEquals("4111111111111111", account.cardDetails?.number)
        assertEquals("08/29", account.cardDetails?.expiry)
        assertNull(account.cardDetails?.securityCode)
        assertEquals("USD", account.currency)
        assertEquals(42L, account.templateId)
        assertFalse(account.includeInTotal)
    }

    @Test
    fun emptyOptionalFieldsDoNotCreateDemoValues() {
        val account = checkNotNull(AccountFormInput(name = "现金", type = AccountType.WALLET).toAccountOrNull(emptyList()))
        assertEquals(0L, account.initialBalance)
        assertNull(account.cardNumber)
        assertNull(account.templateId)
    }

    @Test
    fun digitalWalletDoesNotKeepHiddenCardNumbers() {
        val input = AccountFormInput(name = "钱包", type = AccountType.WALLET, cardNumber = "invalid")
        assertFalse(input.isBankCard)
        assertNull(checkNotNull(input.toAccountOrNull(emptyList())).cardNumber)
    }

    @Test
    fun maximumCentAmountIsExactAndOverflowIsRejected() {
        val input = AccountFormInput(name = "账户", balance = "92233720368547758.07")
        assertEquals(Long.MAX_VALUE, checkNotNull(input.toAccountOrNull(emptyList())).initialBalance)
        assertNull(input.copy(balance = "92233720368547758.08").toAccountOrNull(emptyList()))
    }

    @Test
    fun invalidFieldsCannotBeSavedAsDefaults() {
        val valid = AccountFormInput(name = "账户")
        listOf(
            valid.copy(name = " "),
            valid.copy(balance = "abc"),
            valid.copy(currency = "invalid"),
            valid.copy(cardNumber = "123x"),
            valid.copy(cardNumber = "12345678901234567890"),
            valid.copy(cardExpiry = "13/29"),
            valid.copy(templateId = 42L),
        ).forEach { assertNull(it.toAccountOrNull(emptyList())) }
    }

    @Test
    fun preselectedFaceIsKeptWhenTheRemainingFieldsBecomeValid() {
        val face = CardTemplate(id = 42L, name = "卡面", coverUri = "")
        val draft = AccountFormInput(templateId = face.id)
        assertNull(draft.toAccountOrNull(listOf(face)))
        assertNull(draft.copy(name = "工资卡", cardNumber = "12").toAccountOrNull(listOf(face)))
        assertEquals(face.id, draft.copy(name = "工资卡").toAccountOrNull(listOf(face))?.templateId)
    }

    @Test
    fun deletedTemplatesCannotBeSelected() {
        val template = CardTemplate(id = 42L, name = "旧卡面", coverUri = "", isDeleted = true)
        assertNull(AccountFormInput(name = "账户", templateId = template.id).toAccountOrNull(listOf(template)))
    }

    @Test
    fun editingCanKeepAnAssignedTemplateThatIsNoLongerSelectable() {
        val original = Account(id = 17L, name = "账户", type = AccountType.DEBIT, templateId = 42L)
        val input = AccountFormInput(name = "新名称", templateId = original.templateId)
        val edited = checkNotNull(input.toUpdatedAccountOrNull(original, emptyList()))
        assertEquals("新名称", edited.name)
        assertEquals(original.templateId, edited.templateId)
        assertNull(input.copy(templateId = 43L).toUpdatedAccountOrNull(original, emptyList()))
    }

    @Test
    fun editingChangesMetadataButPreservesIdentityCurrencyAndBalances() {
        val original = Account(
            id = 17L,
            name = "旧名称",
            type = AccountType.DEBIT,
            initialBalance = 10000L,
            currentBalance = 34567L,
            currency = "CNY",
            cardDetails = BankCardDetails(securityCode = "123"),
        )
        val edited = checkNotNull(
            AccountFormInput(
                name = "新名称",
                type = AccountType.CREDIT,
                balance = "999.99",
                currency = "USD",
                cardNumber = "1234",
                includeInTotal = false,
            ).toUpdatedAccountOrNull(original, emptyList()),
        )
        assertEquals(original.id, edited.id)
        assertEquals(original.currency, edited.currency)
        assertEquals(original.currentBalance, edited.currentBalance)
        assertEquals("新名称", edited.name)
        assertEquals(AccountType.CREDIT, edited.type)
        assertEquals(original.initialBalance, edited.initialBalance)
        assertEquals("1234", edited.cardNumber)
        assertEquals("123", edited.cardDetails?.securityCode)
        assertFalse(edited.includeInTotal)
    }

}
