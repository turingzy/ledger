package cn.turingzy.ledger.model.settings

import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.transaction.TransactionType

/** 钱包偏好保存新增收支的优先账户。 */
data class WalletAccountPreferences(
    val expenseAccountId: Long? = null,
    val incomeAccountId: Long? = null,
) {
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
