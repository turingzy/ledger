package cn.turingzy.ledger.ui.feature.wallet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.BankCardDetails
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.settings.WalletAccountPreferences
import cn.turingzy.ledger.ui.component.biz.LocalWalletAccountPreferences
import cn.turingzy.ledger.ui.feature.wallet.component.WalletAccountInfo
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

    @Test fun cardOpensActivityWhileNameRemainsDirectlyEditable() {
        val selections = mutableListOf<Account>()
        compose.setContent {
            LedgerTheme { WalletContent(state, {}, { selections += it }) }
        }
        compose.onNodeWithContentDescription("测试账户").performClick()
        compose.onNodeWithText("测试账户").assertIsDisplayed()
        compose.onNodeWithText("账户详情").assertDoesNotExist()
        compose.onNodeWithContentDescription("账户名称").assert(hasSetTextAction())
        compose.runOnIdle { assertEquals(listOf(account), selections) }
    }

    @Test fun swappingTwoAccountsShowsTheNewFirstCardAndItsDetails() {
        val other = account.copy(id = 43L, name = "第二个账户")
        val wallet = state.copy(accounts = state.accounts + AccountWithTemplate(other))
        val preferences = mutableStateOf(WalletAccountPreferences(order = listOf(account.id, other.id)))
        val selections = mutableListOf<Account>()
        compose.setContent {
            CompositionLocalProvider(LocalWalletAccountPreferences provides preferences.value) {
                LedgerTheme { WalletContent(wallet, {}, { selections += it }) }
            }
        }
        compose.onNodeWithContentDescription(account.name).performClick()

        compose.runOnIdle { preferences.value = preferences.value.copy(order = listOf(other.id, account.id)) }

        compose.onNodeWithContentDescription(other.name).performClick()
        compose.onNodeWithText(other.name).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(account, other), selections) }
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
        compose.onNodeWithText("测试账户").assertIsDisplayed()
    }

    @Test fun cardNumberCanBeRevealedAndCopiedWithoutShowingSecurityCode() {
        val entry = AccountWithTemplate(account.copy(cardDetails = BankCardDetails("1234567812345678", "09/28", "321")))
        var now = 0L
        compose.setContent {
            CompositionLocalProvider(LocalUiInteractionClock provides { now }) {
                LedgerTheme { WalletAccountInfo(entry, emptyList(), {}, {}) }
            }
        }
        compose.onNodeWithText("**** **** **** 5678").assertIsDisplayed()
        compose.onNodeWithContentDescription("复制卡号").assertDoesNotExist()
        val expiryPosition = compose.onNodeWithText("有效期").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithContentDescription("显示卡号").performClick()
        assertEquals(expiryPosition, compose.onNodeWithText("有效期").fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithContentDescription("复制卡号").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("已复制").assertIsDisplayed()
        assertEquals(expiryPosition, compose.onNodeWithText("有效期").fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("1234 5678 1234 5678").assert(!hasSetTextAction())
        compose.onNodeWithText("321").assertDoesNotExist()
        compose.onNodeWithText("安全码").assertDoesNotExist()
        compose.runOnIdle { now = 1000L }
        compose.onNodeWithContentDescription("隐藏卡号").performClick()
        compose.onNodeWithContentDescription("复制卡号").assertDoesNotExist()
        compose.onNodeWithText("**** **** **** 5678").assertIsDisplayed()
    }

    @Test fun existingDigitalWalletCanStillUpdateTheTotalParticipation() {
        val walletAccount = account.copy(type = AccountType.WALLET, includeInTotal = true)
        var saved: Account? = null
        compose.setContent {
            LedgerTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WalletAccountInfo(AccountWithTemplate(walletAccount), emptyList(), onUpdate = { saved = it }, onDelete = {})
                }
            }
        }
        compose.onNodeWithText("数字钱包", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("计入总资产").performScrollTo().performClick()
        compose.onNodeWithText("否").performClick()
        compose.onNodeWithText("否").assertIsDisplayed()
        compose.runOnIdle { assertEquals(walletAccount.copy(includeInTotal = false), saved) }
    }
}
