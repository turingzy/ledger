package cn.turingzy.ledger.ui.feature.wallet.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.feature.wallet.component.WalletAccountInfo
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccountDetailsDeleteTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun creditCardAcceptsATypedNegativeOpeningBalance() {
        var saved: Account? = null
        compose.setContent {
            LedgerTheme { AddAccountSheetContent(onConfirm = { saved = it }) }
        }
        compose.onNodeWithContentDescription("账户名称").performScrollTo().performTextReplacement("信用账户")
        compose.onNodeWithContentDescription("账户类型").performScrollTo().performClick()
        compose.onNodeWithText("现金").assertDoesNotExist()
        compose.onNodeWithText("数字钱包").assertExists()
        compose.onNodeWithText("信用卡").performClick()
        compose.onNodeWithContentDescription("初始余额").performScrollTo().performTextReplacement("-123.45")
        compose.onNodeWithText("卡号").assertExists()
        compose.onNodeWithText("保存账户").performClick()
        compose.runOnIdle {
            assertEquals(-12345L, saved?.initialBalance)
            assertEquals(-12345L, saved?.currentBalance)
        }
    }

    @Test
    fun newAccountCanSaveACurrencySelectedThroughSearch() {
        var saved: Account? = null
        compose.setContent {
            LedgerTheme { AddAccountSheetContent(onConfirm = { saved = it }) }
        }
        compose.onNodeWithContentDescription("账户名称").performScrollTo().performTextReplacement("美元账户")
        compose.onNodeWithContentDescription("币种").performScrollTo().performClick()
        compose.onNodeWithContentDescription("搜索币种").performTextReplacement("usd")
        compose.onNodeWithText("美元 USD").performClick()
        compose.onNodeWithText("保存账户").performClick()
        compose.runOnIdle { assertEquals("USD", saved?.currency) }
    }

    @Test
    fun cancellingCreationReturnsToTheSameCardPicker() {
        val template = CardTemplate(id = 42L, name = "原有卡面", coverUri = "")
        compose.setContent {
            LedgerTheme {
                AddAccountSheetContent(
                    onConfirm = {}, templates = listOf(template), onCreateCardFace = { error("未保存草稿") },
                )
            }
        }
        compose.onNodeWithContentDescription("选择卡面").performScrollTo().performClick()
        val pickerTitleId = compose.onNodeWithText("选择卡面").fetchSemanticsNode().id
        compose.onNodeWithContentDescription("新增卡面").performClick()
        compose.onNodeWithText("新增卡面").assertIsDisplayed()
        compose.onNodeWithContentDescription("确认新增卡面").assertIsNotEnabled()
        compose.onNodeWithContentDescription("取消").performClick()
        assertEquals(pickerTitleId, compose.onNodeWithText("选择卡面").assertIsDisplayed().fetchSemanticsNode().id)
        compose.onNodeWithText("原有卡面").assertIsDisplayed()
    }

    @Test
    fun newAccountCanPickACardFaceBeforeEnteringAName() {
        val template = CardTemplate(id = 42L, name = "可选卡面", coverUri = "")
        var saved: Account? = null
        compose.setContent {
            LedgerTheme { AddAccountSheetContent(onConfirm = { saved = it }, templates = listOf(template)) }
        }
        compose.onNodeWithText("保存账户").assertIsNotEnabled()
        compose.onNodeWithContentDescription("选择卡面").performScrollTo().performClick()
        compose.onNodeWithText("应用卡面").performClick()
        compose.onNodeWithText("保存账户").assertIsNotEnabled()
        compose.onNodeWithContentDescription("账户名称").performScrollTo().performTextReplacement("工资卡")
        compose.onNodeWithText("保存账户").performClick()
        compose.runOnIdle { assertEquals(template.id, saved?.templateId) }
    }

    @Test
    fun accountDetailsThumbnailOpensPickerAndAppliesCardFace() {
        val assignedTemplate = CardTemplate(id = 42L, name = "已选卡面", coverUri = "", isDeleted = true)
        var saved: Account? = null
        compose.setContent {
            LedgerTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WalletAccountInfo(
                        entry = AccountWithTemplate(
                            Account(id = 7L, name = "银行卡", type = AccountType.DEBIT,
                                cardNumber = "1234", templateId = assignedTemplate.id),
                            assignedTemplate,
                        ),
                        templates = listOf(CardTemplate(id = 43L, name = "可选卡面", coverUri = "")),
                        onUpdate = { saved = it }, onDelete = {},
                    )
                }
            }
        }
        compose.onNodeWithText("已选卡面", substring = true).assertDoesNotExist()
        compose.onNodeWithText("储蓄卡", substring = true).assert(!hasClickAction())
        compose.onNodeWithContentDescription("卡面").performScrollTo().performClick()
        compose.onNodeWithText("选择卡面").assertIsDisplayed()
        compose.onNodeWithText("应用卡面").performClick()
        compose.runOnIdle { assertEquals(43L, saved?.templateId) }
    }

    @Test
    fun deletingRequiresConfirmationAndNeverSavesEditedFields() {
        var deletes = 0
        var saves = 0
        compose.setContent {
            LedgerTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WalletAccountInfo(
                        entry = AccountWithTemplate(Account(id = 7L, name = "现金", type = AccountType.WALLET)),
                        templates = emptyList(), onUpdate = { saves++ }, onDelete = { deletes++ },
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("删除账户").performScrollTo().performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, deletes) }
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertEquals(0, deletes) }
        compose.onNodeWithContentDescription("删除账户").performScrollTo().performClick()
        compose.onNodeWithText("删除").performClick()
        compose.runOnIdle {
            assertEquals(1, deletes)
            assertEquals(0, saves)
        }
    }
}
