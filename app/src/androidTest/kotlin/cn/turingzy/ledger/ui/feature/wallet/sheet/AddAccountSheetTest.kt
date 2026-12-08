package cn.turingzy.ledger.ui.feature.wallet.sheet

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AddAccountSheetTest {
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
    fun firstCardFaceSwipeKeepsThePickerTitleInPlace() {
        val faces = listOf(
            CardTemplate(id = 42L, name = "第一张卡面", coverUri = ""),
            CardTemplate(id = 43L, name = "第二张卡面", coverUri = ""),
        )
        compose.setContent {
            LedgerTheme { AddAccountSheetContent(onConfirm = {}, templates = faces) }
        }
        compose.onNodeWithContentDescription("选择卡面").performScrollTo().performClick()
        val title = compose.onNodeWithText("选择卡面").assertIsDisplayed()
        val before = title.fetchSemanticsNode().positionOnScreen.y
        val pager = compose.onNodeWithTag("accountCardFacePager")
        pager.performTouchInput {
            down(Offset(width * 0.85f, center.y))
            repeat(4) { moveBy(Offset(-width * 0.16f, 0f)) }
        }
        assertEquals(before, title.fetchSemanticsNode().positionOnScreen.y)
        pager.performTouchInput { up() }
        compose.onNodeWithText("第二张卡面").assertIsDisplayed()
        assertEquals(before, title.fetchSemanticsNode().positionOnScreen.y)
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
}
