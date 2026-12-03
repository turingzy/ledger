package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ParseRulesMigrationTest {
    @get:Rule val compose = createComposeRule()
    private val rule = defaultParseRulePreviews().first()

    @Test fun editingSavesImmediatelyAndPreservesOtherMappings() {
        val initial = rule.copy(expenseCategoryId = 9L, incomeCategoryId = 7L)
        var saved: ParseRulePreview? = null
        compose.setContent { LedgerTheme {
            ParseRulesScreen(emptyList(), listOf(initial), { saved = it }, {}, {})
        } }
        compose.onNodeWithText(rule.name).performClick()
        compose.onNodeWithContentDescription("规则名称").performTextReplacement("  更新规则  ")
        compose.runOnIdle { assertEquals(initial.copy(name = "更新规则"), saved) }
        compose.onNodeWithText("规则详情").assertIsDisplayed()
    }

    @Test fun invalidDraftCannotSaveAndBackDoesNotDiscardTheList() {
        var saved: ParseRulePreview? = null
        var dismissed = false
        compose.setContent { LedgerTheme {
            ParseRulesScreen(emptyList(), listOf(rule), { saved = it }, {}, { dismissed = true })
        } }
        compose.onNodeWithText(rule.name).performClick()
        compose.onNodeWithContentDescription("规则名称").performTextReplacement(" ")
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText(rule.name).assertIsDisplayed()
        compose.runOnIdle { assertNull(saved); assertEquals(false, dismissed) }
    }

    @Test fun spacesAddColumnTagsAndCloseRemovesOne() {
        var saved: ParseRulePreview? = null
        compose.setContent { LedgerTheme {
            ParseRulesScreen(emptyList(), listOf(rule), { saved = it }, {}, {})
        } }
        compose.onNodeWithText(rule.name).performClick()
        compose.onNodeWithContentDescription("金额").performScrollTo().performTextInput("手续费 优惠 ")
        compose.onNodeWithContentDescription("移除列 手续费").performClick()
        compose.onNodeWithContentDescription("移除列 手续费").assertDoesNotExist()
        compose.onNodeWithContentDescription("移除列 优惠").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("金额", "优惠"), saved?.mappedAmountColumns) }
    }

    @Test fun deleteKeepsTheOriginalRuleIdAndReturnsToTheList() {
        var deleted: Long? = null
        compose.setContent { LedgerTheme {
            ParseRulesScreen(emptyList(), listOf(rule), {}, { deleted = it }, {})
        } }
        compose.onNodeWithText(rule.name).performClick()
        compose.onNodeWithContentDescription("删除规则").performClick()
        compose.runOnIdle { assertNull(deleted) }
        compose.onNodeWithText("删除").performClick()
        compose.runOnIdle { assertEquals(rule.id, deleted) }
        compose.onNodeWithText("账单导入规则").assertIsDisplayed()
    }
}
