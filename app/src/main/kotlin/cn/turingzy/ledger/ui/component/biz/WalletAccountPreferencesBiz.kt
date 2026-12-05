package cn.turingzy.ledger.ui.component.biz

import androidx.compose.runtime.compositionLocalOf
import cn.turingzy.ledger.model.settings.WalletAccountPreferences

/** 让钱包和账单表单同时读取当前账本的账户偏好。 */
internal val LocalWalletAccountPreferences = compositionLocalOf { WalletAccountPreferences() }
