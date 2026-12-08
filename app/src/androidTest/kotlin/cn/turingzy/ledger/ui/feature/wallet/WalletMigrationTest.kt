package cn.turingzy.ledger.ui.feature.wallet

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.BankCardDetails
import cn.turingzy.ledger.ui.interaction.LocalUiInteractionClock
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WalletMigrationTest {
    @get:Rule val compose = createComposeRule()
    private val account = Account(42L, "测试账户", AccountType.DEBIT, currentBalance = 12345L)
    private val state = WalletUiState.Success(
        accounts = listOf(AccountWithTemplate(account)),
        totals = WalletCurrencyTotals("CNY", assets = 12345L),
    )

    @Test fun cardOpensActivityWithoutInlineAccountInfo() {
        val selections = mutableListOf<Account>()
        compose.setContent {
            LedgerTheme { WalletContent(state, {}, { selections += it }) }
        }
        compose.onNodeWithContentDescription("测试账户").performClick()
        compose.onNodeWithContentDescription("账户名称").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(account), selections) }
    }

    @Test fun addingAnAccountKeepsTheFirstCardActive() {
        val other = account.copy(id = 43L, name = "第二个账户")
        val wallet = mutableStateOf(state)
        val selections = mutableListOf<Account>()
        val transfers = mutableListOf<Long>()
        compose.setContent {
            LedgerTheme { WalletContent(wallet.value, {}, { selections += it }, onTransfer = { transfers += it }) }
        }
        compose.runOnIdle {
            wallet.value = state.copy(accounts = state.accounts + AccountWithTemplate(other))
        }

        compose.onNodeWithContentDescription(account.name).performClick()
        compose.onNodeWithText("转账").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(account), selections)
            assertEquals(listOf(account.id), transfers)
        }
    }

    @Test fun fullCardNumberIsMaskedBelowTheBalanceAndCanBeRevealed() {
        val entry = AccountWithTemplate(account.copy(
            cardNumber = "0123",
            cardDetails = BankCardDetails(number = "4111111111110123"),
        ))
        compose.setContent {
            LedgerTheme { WalletContent(state.copy(accounts = listOf(entry)), {}, {}) }
        }
        val masked = compose.onNodeWithText("•••• •••• •••• 0123", useUnmergedTree = true)
        val visible = compose.onNodeWithText("4111 1111 1111 0123", useUnmergedTree = true)
        masked.performScrollTo().assertIsDisplayed()
        visible.assertDoesNotExist()
        compose.onNodeWithContentDescription("显示卡号").performClick()
        visible.assertIsDisplayed()
        compose.onNodeWithContentDescription("隐藏卡号").performClick()
        masked.assertIsDisplayed()
        visible.assertDoesNotExist()
    }

    @Test fun emptyDeckShowsPlaceholderAndAddIsDebounced() {
        var now = 0L
        var additions = 0
        compose.setContent {
            CompositionLocalProvider(LocalUiInteractionClock provides { now }) {
                LedgerTheme { WalletContent(state.copy(accounts = emptyList()), { additions++ }, {}) }
            }
        }
        compose.onNodeWithText("暂无账户").assertIsDisplayed()
        val addAccount = compose.onNodeWithContentDescription("添加账户").assertHasClickAction()
        addAccount.performClick().performClick()
        compose.runOnIdle { assertEquals(1, additions); now = 400L }
        addAccount.performClick()
        compose.runOnIdle { assertEquals(2, additions) }
    }

    @Test fun missingRatesKeepAccountsAccessibleWithoutShowingAnAssetTotal() {
        compose.setContent { LedgerTheme { WalletContent(state.copy(amountsAvailable = false), {}, {}) } }
        compose.onNodeWithText("总资产").assertDoesNotExist()
        compose.onNodeWithContentDescription(account.name).assertIsDisplayed()
    }
}
