package cn.turingzy.ledger.ui.feature.wallet

import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.AccountWithTemplate

/**
 * 钱包页面 UI 状态密封接口。
 */
sealed interface WalletUiState {
    /**
     * 正在加载数据状态。
     */
    data object Loading : WalletUiState

    /**
     * 钱包数据加载成功状态。
     *
     * @property accounts 账户及关联模板列表
     * @property totals 按本位币汇总的资产和收支
     * @property templates 可用的银行卡卡面模板列表
     * @property amountsAvailable 汇率及金额是否有效可用（若缺失汇率可能为 false）
     */
    data class Success(
        val accounts: List<AccountWithTemplate>,
        val totals: WalletCurrencyTotals,
        val templates: List<CardTemplate> = emptyList(),
        val amountsAvailable: Boolean = true,
    ) : WalletUiState
}
