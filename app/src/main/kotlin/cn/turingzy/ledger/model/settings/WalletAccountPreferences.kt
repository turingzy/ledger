package cn.turingzy.ledger.model.settings

import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.transaction.TransactionType
import kotlinx.serialization.Serializable

/** 钱包卡片和记账选择器共用账户顺序，优先账户仅用于新增收支。 */
@Serializable
data class WalletAccountPreferences(
    val order: List<Long> = emptyList(),
    val expenseAccountId: Long? = null,
    val incomeAccountId: Long? = null,
) {
    /** 按已保存的顺序排列有效账户，新账户沿用原列表顺序并追加在末尾。 */
    internal fun sort(accounts: List<AccountWithTemplate>): List<AccountWithTemplate> {
        if (order.isEmpty()) return accounts
        val byId = accounts.associateBy { it.account.id }
        val orderedIds = order.toSet()
        return orderedIds.mapNotNull(byId::get) + accounts.filter { it.account.id !in orderedIds }
    }

    /** 读取对应收支类型的优先账户，转账没有预选来源。 */
    internal fun preferredAccountId(type: TransactionType): Long? = when (type) {
        TransactionType.EXPENSE -> expenseAccountId
        TransactionType.INCOME -> incomeAccountId
        TransactionType.TRANSFER -> null
    }

    /** 账户不存在或已经删除时，回到未选择状态。 */
    internal fun preferredAccount(type: TransactionType, accounts: List<AccountWithTemplate>): Long? =
        preferredAccountId(type)?.takeIf { selected -> accounts.any { it.account.id == selected && !it.account.isDeleted } }
}
