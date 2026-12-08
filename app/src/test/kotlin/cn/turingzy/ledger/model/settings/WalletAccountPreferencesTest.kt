package cn.turingzy.ledger.model.settings

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.transaction.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalletAccountPreferencesTest {
    @Test
    fun preferredAccountsRequireActiveAccountsAndDoNotApplyToTransfers() {
        val preferences = WalletAccountPreferences(expenseAccountId = 1, incomeAccountId = 2)
        val active = listOf(account(1), account(2))

        assertEquals(1L, preferences.preferredAccount(TransactionType.EXPENSE, active))
        assertEquals(2L, preferences.preferredAccount(TransactionType.INCOME, active))
        assertNull(preferences.preferredAccount(TransactionType.TRANSFER, active))
        assertNull(preferences.preferredAccount(TransactionType.EXPENSE, listOf(account(1, deleted = true))))
        assertNull(preferences.preferredAccount(TransactionType.INCOME, listOf(account(1))))
    }

    /** 构造优先账户检查所需的账户。 */
    private fun account(id: Long, deleted: Boolean = false) = AccountWithTemplate(
        Account(id = id, name = "Account $id", type = AccountType.WALLET, isDeleted = deleted),
    )
}
