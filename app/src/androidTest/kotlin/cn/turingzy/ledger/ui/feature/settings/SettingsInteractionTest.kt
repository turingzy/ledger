package cn.turingzy.ledger.ui.feature.settings

import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.feature.settings.screen.AboutScreen
import cn.turingzy.ledger.ui.feature.settings.screen.BillTransferScreen
import cn.turingzy.ledger.ui.feature.settings.screen.CardTemplateManagementScreen
import cn.turingzy.ledger.ui.feature.settings.screen.OpenSourceLibrariesScreen
import cn.turingzy.ledger.ui.feature.settings.screen.ParseRulePreview
import cn.turingzy.ledger.ui.feature.settings.screen.ParseRulesScreen
import cn.turingzy.ledger.ui.feature.settings.screen.defaultParseRulePreviews
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.SideEffect
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import androidx.test.espresso.Espresso.pressBack
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.category.CategoryWithIcon
import cn.turingzy.ledger.model.category.Icon as ModelIcon
import cn.turingzy.ledger.navigation.SettingsDestination
import cn.turingzy.ledger.navigation.SettingsNavigation
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.interaction.LocalUiInteractionClock
import cn.turingzy.ledger.ui.theme.LedgerInteractionStyle
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

class SettingsInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun scrollingSubpageKeepsTheTitleAndActionsFixed() {
        var actionCount = 0
        compose.setContent {
            LedgerTheme {
                SettingsSubpageScaffold(title = "子页标题", onBack = {}, actions = {
                    cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton(
                        MaterialSymbols.Check, "保存子页", { actionCount++ },
                    )
                }) {
                    Column(Modifier.fillMaxSize().settingsPageScroll().testTag("subpageScroll")) {
                        repeat(60) { androidx.compose.material3.Text("内容 $it", Modifier.padding(vertical = 12.dp)) }
                    }
                }
            }
        }
        val before = compose.onNodeWithText("子页标题").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("subpageScroll").performTouchInput { swipeUp() }
        assertEquals(before, compose.onNodeWithText("子页标题").fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithContentDescription("保存子页").performClick()
        compose.runOnIdle { assertEquals(1, actionCount) }
        compose.onNodeWithContentDescription("回到顶部").assertDoesNotExist()
    }

    @Test
    fun subpageBackButtonSitsBesideTheTitle() {
        var backCount = 0
        compose.setContent {
            LedgerTheme {
                SettingsSubpageScaffold(title = "设置子页", onBack = { backCount++ }) {}
            }
        }
        val title = compose.onNodeWithText("设置子页").fetchSemanticsNode().boundsInRoot
        val back = compose.onNodeWithContentDescription("返回").fetchSemanticsNode().boundsInRoot
        assertTrue(back.right <= title.left)
        assertEquals(title.center.y, back.center.y, 1f)
        compose.onNodeWithContentDescription("返回").performClick()
        compose.runOnIdle { assertEquals(1, backCount) }
    }

    @Test
    fun detailNavigationRestoresTheRootBarAtTheStartOfTheReturnTransition() {
        var isSubpage = false
        compose.setContent {
            LedgerTheme {
                SettingsNavigation(
                    modifier = Modifier.fillMaxSize(),
                    onSubpageChange = { isSubpage = it },
                ) { destination, navigate, back ->
                    if (destination == SettingsDestination.ROOT) {
                        SettingsContent(
                            uiState = SettingsUiState.Success(categories = emptyList()),
                            onParseRulesClick = { navigate(SettingsDestination.PARSE_RULES) },
                            onCardManagementClick = { navigate(SettingsDestination.CARDS) },
                            onBillTransferClick = { navigate(SettingsDestination.BILL_TRANSFER) },
                            onAboutClick = { navigate(SettingsDestination.ABOUT) },
                        )
                    } else if (destination == SettingsDestination.OPEN_SOURCE_LICENSES) {
                        OpenSourceLibrariesScreen(onBack = back)
                    } else {
                        AboutScreen(
                            versionName = "1.0.0",
                            onDismissRequest = back,
                            onOpenSourceClick = { navigate(SettingsDestination.OPEN_SOURCE_LICENSES) },
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("关于").performClick()
        compose.onNodeWithText("Version 1.0.0").assertIsDisplayed()
        compose.runOnIdle { assertTrue(isSubpage) }
        compose.onNodeWithText("开源许可证").performClick()
        compose.onNodeWithText("Kotlin").assertIsDisplayed()
        compose.runOnIdle { assertTrue(isSubpage) }
        pressBack()
        compose.onNodeWithText("Version 1.0.0").assertIsDisplayed()
        compose.runOnIdle { assertTrue(isSubpage) }
        val buttonTop = compose.onNodeWithContentDescription("返回").fetchSemanticsNode().boundsInRoot.top
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("返回").performClick()
        compose.mainClock.advanceTimeBy(80)
        compose.runOnIdle { assertEquals(false, isSubpage) }
        assertEquals(buttonTop, compose.onNodeWithContentDescription("返回").fetchSemanticsNode().boundsInRoot.top, 0.5f)
        compose.mainClock.advanceTimeBy(400)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("卡面管理").assertIsDisplayed()
    }

    @Test
    fun aboutShowsUpToDateOnlyAfterCheckingTheInstalledVersion() {
        compose.setContent {
            LedgerTheme {
                AboutScreen("1.0.0", onDismissRequest = {}, onCheckLatest = { "v1.0.0" })
            }
        }
        compose.onNodeWithContentDescription("Ledger 应用图标").assertIsDisplayed()
        compose.onNodeWithText("检查更新").assertDoesNotExist()
        compose.onNodeWithText("已是最新").assertDoesNotExist()
        val updates = compose.onNodeWithText("版本更新").assertTextEquals("版本更新", "Version 1.0.0")
        val licenses = compose.onNodeWithText("开源许可证")
        assertEquals(licenses.fetchSemanticsNode().boundsInRoot.height, updates.fetchSemanticsNode().boundsInRoot.height, 1f)
        updates.performClick()
        compose.onNodeWithText("已是最新").assertIsDisplayed()
    }

    @Test
    fun importAccountWithoutThumbnailStartsAtMenuContentEdge() {
        compose.setContent {
            LedgerTheme {
                BillTransferScreen(
                    rules = defaultParseRulePreviews(),
                    onDismissRequest = {},
                    accounts = listOf(AccountWithTemplate(Account(id = 7L, name = "日常账户", type = AccountType.WALLET))),
                )
            }
        }
        compose.onNodeWithContentDescription("导入账户").performClick()
        val withoutThumbnail = compose.onNodeWithText("无账户", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val withThumbnail = compose.onNodeWithText("日常账户", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(withoutThumbnail.left < withThumbnail.left)
        assertTrue(withoutThumbnail.top < withThumbnail.top)
    }

    @Test
    fun ruleChoiceReturnsToEditorBeforeLeavingRules() {
        var dismissed = false
        compose.setContent {
            LedgerTheme {
                ParseRulesScreen(
                    categories = emptyList(), rules = emptyList(),
                    onSaveRule = {}, onDeleteRule = {}, onDismissRequest = { dismissed = true },
                )
            }
        }
        compose.onNodeWithContentDescription("新增解析规则").performClick()
        compose.onNodeWithContentDescription("支出").performScrollTo().performClick()
        compose.onNodeWithTag("ruleExpenseCategoryOptions").assertIsDisplayed()
        pressBack()
        compose.onNodeWithText("新增规则").assertIsDisplayed()
        pressBack()
        compose.onNodeWithText("暂无解析规则，点击右上角添加").assertIsDisplayed()
        compose.runOnIdle { assertEquals(false, dismissed) }
        compose.onNodeWithContentDescription("返回").performClick()
        compose.runOnIdle { assertEquals(true, dismissed) }
    }

    @Test
    fun ruleDropdownsSelectFallbackCategoriesWithoutLeavingEditor() {
        var saved: ParseRulePreview? = null
        compose.setContent {
            LedgerTheme {
                ParseRulesScreen(
                    categories = listOf(
                        CategoryWithIcon(
                            Category(id = 9L, name = "餐饮", type = CategoryType.EXPENSE, iconId = 1L),
                            ModelIcon(id = 1L, keyName = "food", displayName = "餐饮", iconUri = "res://food"),
                        ),
                        CategoryWithIcon(
                            Category(id = 7L, name = "工资", type = CategoryType.INCOME, iconId = 1L),
                            ModelIcon(id = 1L, keyName = "food", displayName = "餐饮", iconUri = "res://food"),
                        ),
                    ),
                    rules = defaultParseRulePreviews(),
                    onSaveRule = { saved = it }, onDeleteRule = {}, onDismissRequest = {},
                )
            }
        }
        compose.onNodeWithText("通用账单").performClick()
        val titleBounds = compose.onNodeWithText("规则详情").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("收入").performScrollTo().performClick()
        compose.onNodeWithTag("ruleIncomeCategoryOptions").assertIsDisplayed()
        compose.onNodeWithText("工资").performClick()
        compose.onNodeWithTag("ruleIncomeCategoryOptions").assertDoesNotExist()
        compose.onNodeWithContentDescription("支出").performScrollTo().performClick()
        compose.onNodeWithTag("ruleExpenseCategoryOptions").assertIsDisplayed()
        compose.onNodeWithContentDescription("搜索分类").performTextInput("餐")
        compose.onNodeWithText("餐饮").performClick()
        compose.onNodeWithTag("ruleExpenseCategoryOptions").assertDoesNotExist()
        assertEquals(titleBounds, compose.onNodeWithText("规则详情").fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithContentDescription("保存规则").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(7L, checkNotNull(saved).incomeCategoryId)
            assertEquals(9L, checkNotNull(saved).expenseCategoryId)
        }
    }

    @Test
    fun existingRuleRequiresDeleteConfirmationDialog() {
        var deleted: Long? = null
        val rules = defaultParseRulePreviews()
        compose.setContent {
            LedgerTheme {
                ParseRulesScreen(
                    categories = emptyList(), rules = rules,
                    onSaveRule = {}, onDeleteRule = { deleted = it }, onDismissRequest = {},
                )
            }
        }
        compose.onNodeWithText(rules.first().name).performClick()
        compose.onNodeWithContentDescription("删除规则").performClick()
        compose.onNodeWithText("确定删除导入规则「${rules.first().name}」吗？").assertIsDisplayed()
        compose.runOnIdle { assertEquals(null, deleted) }
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("删除").assertDoesNotExist()
        compose.onNodeWithContentDescription("删除规则").performClick()
        compose.onNodeWithText("删除").performClick()
        compose.runOnIdle { assertEquals(rules.first().id, deleted) }
    }

    @Test
    fun newRuleKeyboardKeepsBackgroundTitleAndBackButtonStationary() {
        assertRuleKeyboardKeepsPageStationary(existing = false)
    }

    @Test
    fun existingRuleKeyboardKeepsBackgroundTitleAndBackButtonStationary() {
        assertRuleKeyboardKeepsPageStationary(existing = true)
    }

    private fun assertRuleKeyboardKeepsPageStationary(existing: Boolean) {
        var hostWindow: Window? = null
        compose.setContent {
            val activity = LocalActivity.current
            SideEffect { hostWindow = activity?.window }
            LedgerTheme {
                ParseRulesScreen(
                    categories = emptyList(), rules = defaultParseRulePreviews(),
                    onSaveRule = {}, onDeleteRule = {}, onDismissRequest = {},
                )
            }
        }
        val originalMode = compose.runOnIdle { checkNotNull(hostWindow).attributes.softInputMode }
        if (existing) compose.onNodeWithText("通用账单").performClick()
        else compose.onNodeWithContentDescription("新增解析规则").performClick()
        val title = if (existing) "规则详情" else "新增规则"
        val pageBounds = compose.onNodeWithTag("parseRulePage").fetchSemanticsNode().boundsInRoot
        val titleBounds = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
        val back = compose.onNodeWithContentDescription(if (existing) "返回" else "取消")
        val backBounds = back.fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("备注").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.runOnIdle {
                hostWindow?.decorView?.let { ViewCompat.getRootWindowInsets(it)?.isVisible(WindowInsetsCompat.Type.ime()) } == true
            }
        }
        compose.onNodeWithContentDescription("备注").performTextInput("键盘回归测试")
        compose.runOnIdle {
            assertEquals(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING,
                checkNotNull(hostWindow).attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
            )
        }
        assertEquals(pageBounds, compose.onNodeWithTag("parseRulePage").fetchSemanticsNode().boundsInRoot)
        assertEquals(titleBounds, compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot)
        assertEquals(backBounds, back.fetchSemanticsNode().boundsInRoot)
        closeSoftKeyboard()
        back.performClick()
        compose.onNodeWithText("账单导入规则").assertIsDisplayed()
        compose.runOnIdle { assertEquals(originalMode, checkNotNull(hostWindow).attributes.softInputMode) }
    }

    @Test
    fun addingCardFaceOpensASecondPageAndCancelKeepsTheExistingFace() {
        var deleted: Long? = null
        val clock = { compose.mainClock.currentTime }
        compose.setContent {
            CompositionLocalProvider(LocalUiInteractionClock provides clock) {
                LedgerTheme {
                    CardTemplateManagementScreen(
                        templates = listOf(CardTemplate(id = 1L, name = "原有卡面", coverUri = "res://card")),
                        onCreate = { 2L }, onUpdate = {}, onDelete = { deleted = it }, onCopyImage = { it.toString() },
                        onDismissRequest = {},
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("新增卡面").performClick()
        compose.onNodeWithText("新增卡面").assertIsDisplayed()
        val titleTop = compose.onNodeWithText("新增卡面").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithContentDescription("卡面名称").performClick().performTextInput("新卡面")
        compose.onNodeWithContentDescription("卡面名称").assertTextEquals("新卡面")
        assertEquals(titleTop, compose.onNodeWithText("新增卡面").fetchSemanticsNode().boundsInRoot.top, 0.5f)
        compose.onNodeWithContentDescription("确认新增卡面").assertIsNotEnabled()
        compose.onNodeWithContentDescription("取消").performClick()
        compose.onNodeWithContentDescription("卡面名称").assertTextEquals("原有卡面")
        compose.onNodeWithText("更换卡面").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("新卡面").assertDoesNotExist()
        compose.onNodeWithText("删除卡面").performScrollTo().performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNodeWithText("确定删除这张卡面吗？").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithContentDescription("卡面名称").assertTextEquals("原有卡面")
        compose.runOnIdle { assertEquals(null, deleted) }
        compose.mainClock.advanceTimeBy(LedgerInteractionStyle.clickDebounceMillis)
        compose.onNodeWithText("删除卡面").performScrollTo().performClick()
        compose.onNodeWithText("删除").performClick()
        compose.runOnIdle { assertEquals(1L, deleted) }
        compose.onNodeWithText("新增卡面").assertIsDisplayed()
        compose.onNodeWithText("上传卡面图片").assertIsDisplayed()
    }

    @Test
    fun compactRowShowsBackgroundAfterQuickTapInsideScrollableList() {
        var clicks = 0
        compose.setContent {
            LedgerTheme {
                Column(Modifier.background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState())) {
                    SettingsRowItem(
                        icon = MaterialSymbols.Info,
                        iconColor = MaterialTheme.colorScheme.primary,
                        title = "关于",
                        onClick = { clicks++ },
                        modifier = Modifier.testTag("row"),
                    )
                }
            }
        }
        val target = compose.onNodeWithTag("row")
        target.assertHeightIsEqualTo(48.dp)
        val before = target.captureToImage().toPixelMap()
        compose.mainClock.autoAdvance = false
        target.performTouchInput { down(center); up() }
        compose.mainClock.advanceTimeBy(80)
        val feedback = target.captureToImage().toPixelMap()
        assertNotEquals(before[2, 2], feedback[2, 2])
        compose.runOnIdle { assertEquals(1, clicks) }
        compose.mainClock.advanceTimeBy(400)
        val released = target.captureToImage().toPixelMap()
        assertEquals(before[2, 2], released[2, 2])
        compose.mainClock.autoAdvance = true
    }
}
