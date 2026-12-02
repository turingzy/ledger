package cn.turingzy.ledger.ui.feature.wallet.component

import android.content.res.Resources
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.AccountType

/** 获取账户类型的本地化显示名称。 */
internal fun AccountType.displayName(resources: Resources): String = resources.getString(
    when (this) {
        AccountType.DEBIT -> R.string.ui_debit_card
        AccountType.CREDIT -> R.string.ui_credit_card
        AccountType.WALLET -> R.string.ui_digital_wallet
    },
)
