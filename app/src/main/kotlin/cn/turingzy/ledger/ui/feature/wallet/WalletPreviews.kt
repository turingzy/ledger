package cn.turingzy.ledger.ui.feature.wallet

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.BankCardDetails
import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.ui.theme.LedgerTheme

private fun previewAccounts(): List<AccountWithTemplate> = listOf(
    Account(
        1L, "工资卡", AccountType.DEBIT, initialBalance = 800000L, currentBalance = 1234500L,
        cardNumber = "5678", cardDetails = BankCardDetails(number = "6222000012345678"),
    ),
    Account(2L, "数字钱包", AccountType.WALLET, currentBalance = 56000L),
    Account(
        3L, "信用卡", AccountType.CREDIT, currentBalance = -230000L,
        cardNumber = "9012", cardDetails = BankCardDetails(number = "4392000012349012"),
    ),
).mapIndexed { index, account ->
    val face = BuiltInCardFace.entries.getOrNull(index)
    AccountWithTemplate(account.copy(templateId = face?.id), face?.asTemplate())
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
