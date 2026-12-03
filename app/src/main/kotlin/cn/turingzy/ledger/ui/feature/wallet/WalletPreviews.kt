package cn.turingzy.ledger.ui.feature.wallet

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.BankCardDetails
import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.ui.feature.wallet.component.WalletAccountInfo
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.theme.LedgerTheme

private fun previewAccounts(): List<AccountWithTemplate> = listOf(
    Account(
        1L, "工资卡", AccountType.DEBIT, initialBalance = 800000L, currentBalance = 1234500L,
        cardNumber = "5678", cardDetails = BankCardDetails("6222000012345678", "09/28"),
    ),
    Account(2L, "数字钱包", AccountType.WALLET, currentBalance = 56000L),
    Account(3L, "信用卡", AccountType.CREDIT, currentBalance = -230000L, cardNumber = "4392000012349012"),
).zip(BuiltInCardFace.entries) { account, face ->
    AccountWithTemplate(account.copy(templateId = face.id), face.asTemplate())
}

internal class WalletPreviewProvider : PreviewParameterProvider<WalletUiState> {
    override val values: Sequence<WalletUiState> = sequence {
        val accounts = previewAccounts()
        val empty = WalletUiState.Success(accounts = emptyList(), totals = WalletCurrencyTotals("CNY"))
        val populated = empty.copy(
            accounts = accounts,
            totals = WalletCurrencyTotals("CNY", assets = 1110500L, expense = 25000L, income = 600000L),
            templates = accounts.mapNotNull { it.template },
        )
        yield(WalletUiState.Loading)
        yield(empty)
        yield(populated.copy(accounts = accounts.take(1)))
        yield(populated)
        yield(populated.copy(accounts = accounts.map { item ->
            if (item.account.id == 2L) item.copy(account = item.account.copy(currency = "USD")) else item
        }))
        yield(populated.copy(amountsAvailable = false))
        yield(populated.copy(accounts = listOf(accounts.first().let {
            it.copy(account = it.account.copy(name = "用于核对账户信息排版的长名称"))
        })))
    }
}

@Preview(name = "Wallet Light", showBackground = true, showSystemUi = true, widthDp = 420, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Wallet Dark", showBackground = true, showSystemUi = true, widthDp = 420, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WalletPreview(@PreviewParameter(WalletPreviewProvider::class) state: WalletUiState) {
    LedgerTheme {
        when (state) {
            WalletUiState.Loading -> WalletContent(state, {}, {}, accounts = previewAccounts())
            is WalletUiState.Success -> WalletContent(state, {}, {})
        }
    }
}

/** 单独预览账户资料，便于核对窄屏排版和深色模式下的数字层级。 */
@Preview(name = "Account details · compact", widthDp = 320, locale = "zh")
@Preview(name = "Account details · dark", widthDp = 390, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WalletAccountInfoPreview() {
    val entry = previewAccounts().first()
    LedgerTheme {
        Box(Modifier.background(LedgerStyle.colors.background).padding(LedgerStyle.spacing.pageHorizontal)) {
            WalletAccountInfo(entry, listOfNotNull(entry.template), {}, {})
        }
    }
}
