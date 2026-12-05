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
    fun sortingAppendsNewAccountsAndSkipsUnknownIds() {
        val preferences = WalletAccountPreferences(order = listOf(3, 4, 1, 3))
        val accounts = listOf(account(1), account(2), account(3), account(5))

        assertEquals(listOf(3L, 1L, 2L, 5L), preferences.sort(accounts).map { it.account.id })
    }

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

    /** 构造只包含排序和优先账户检查所需字段的账户。 */
    private fun account(id: Long, deleted: Boolean = false) = AccountWithTemplate(
        Account(id = id, name = "Account $id", type = AccountType.WALLET, isDeleted = deleted),
    )
}
