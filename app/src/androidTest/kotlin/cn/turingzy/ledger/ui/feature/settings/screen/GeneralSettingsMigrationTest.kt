package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.turingzy.ledger.ui.component.input.GeneralPreferencesForm
import cn.turingzy.ledger.ui.component.input.LockedReportingCurrency
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.GeneralOptions
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GeneralSettingsMigrationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun preferenceSelectionAppliesWithoutAConfirmationButton() {
        var changed: AppPreferences? = null
        compose.setContent { Content(onPreferencesChange = { changed = it }) }
        compose.onNode(hasText("汇总币种") and hasText("CNY") and hasContentDescription("汇总币种已锁定"))
            .assertHasNoClickAction()
        compose.onNodeWithText("人民币 CNY").assertDoesNotExist()
        compose.onNodeWithContentDescription("语言").performClick()
        compose.onNode(hasText("跟随系统") and hasAnyAncestor(hasTestTag("dropdownOptions"))).assertDoesNotExist()
        compose.onNode(hasText("English") and hasAnyAncestor(hasTestTag("dropdownOptions"))).performClick()
        compose.onNodeWithTag("dropdownOptions").assertDoesNotExist()
        compose.runOnIdle { assertEquals("en", changed?.language) }
        compose.onNodeWithContentDescription("保存").assertDoesNotExist()
        compose.onNodeWithText("汇率").assertDoesNotExist()
    }

    @Test fun busyDisablesSelectionAndEditingButKeepsBackAvailable() {
        var backs = 0
        compose.setContent { Content(busy = true, onBack = { backs++ }) }
        compose.onNodeWithContentDescription("保存").assertDoesNotExist()
        compose.onNodeWithContentDescription("语言").assertIsNotEnabled()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test fun copyTimeInfoOpensAndClosesWithoutChangingThePreference() {
        var changed: AppPreferences? = null
        compose.setContent { Content(onPreferencesChange = { changed = it }) }
        val info = compose.onNodeWithContentDescription("复制账单的时间")
        info.performScrollTo().performClick()

        val explanation = compose.onNodeWithText("开启时，新账单使用点击确认复制时的时间。关闭时，新账单使用原账单的时间。")
        explanation.assertIsDisplayed()
        compose.onNodeWithText("确定").performClick()
        explanation.assertDoesNotExist()
        compose.onNodeWithContentDescription("复制账单时使用当前时间").assertIsOff()
        compose.runOnIdle { assertEquals(null, changed) }
    }

    @Test fun firstUseConfirmsLanguageThemeAndCurrencyTogether() {
        var confirmed: AppPreferences? = null
        compose.setContent {
            LedgerTheme {
                var draft by remember { mutableStateOf(AppPreferences()) }
                LedgerSetupScreen(draft, busy = false, message = null, onPreferencesChange = { draft = it }, onConfirm = { confirmed = it })
            }
        }
        compose.onNodeWithText("初始化").assertIsDisplayed()
        compose.onNodeWithContentDescription("汇总币种的作用")
            .assertWidthIsEqualTo(LedgerStyle.icons.default)
            .assertHeightIsEqualTo(LedgerStyle.icons.default)
            .performClick()
        compose.onNodeWithText("会先折算成汇总币种再相加", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("dropdownOptions").assertDoesNotExist()
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("确认").assertIsNotEnabled()
        compose.onNodeWithContentDescription("语言").performClick()
        compose.onNode(hasText("English") and hasAnyAncestor(hasTestTag("dropdownOptions"))).performClick()
        compose.onNodeWithContentDescription("主题").performClick()
        compose.onNode(hasText("深色") and hasAnyAncestor(hasTestTag("dropdownOptions"))).performClick()
        compose.onNodeWithText("确认").assertIsNotEnabled()
        compose.onNodeWithContentDescription("汇总币种").performClick()
        val search = compose.onNodeWithContentDescription("搜索币种")
        search.performTextInput("  cny  ")
        compose.onNode(hasText("人民币 CNY") and hasAnyAncestor(hasTestTag("dropdownOptions"))).performClick()
        compose.onNodeWithText("确认后无法更改", substring = true).assertIsDisplayed()
        compose.onNodeWithText("确认").performClick()
        compose.runOnIdle { assertEquals(AppPreferences(language = "en", theme = "dark", primaryCurrency = "CNY"), confirmed) }
    }

    @Test fun reportingCurrencyMenuOpensWithTheSuggestedOptionCentered() {
        compose.setContent {
            LedgerTheme {
                LedgerSetupScreen(
                    AppPreferences(reportingCurrencySuggestion = "CNY"), busy = false, message = null,
                    onPreferencesChange = {}, onConfirm = {},
                )
            }
        }
        compose.onNodeWithContentDescription("汇总币种").assert(hasText("CNY")).performClick()
        val menu = compose.onNodeWithTag("dropdownOptions").getUnclippedBoundsInRoot()
        val selected = compose.onNode(hasText("人民币 CNY") and hasAnyAncestor(hasTestTag("dropdownOptions")))
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val menuCenter = (menu.top + menu.bottom).value / 2
        val selectedCenter = (selected.top + selected.bottom).value / 2
        assertEquals(menuCenter, selectedCenter, 1f)
    }

    @Test fun currencySearchMatchesDisplayedNamesAndCanBeCleared() {
        compose.setContent {
            LedgerTheme {
                LedgerSetupScreen(
                    AppPreferences(reportingCurrencySuggestion = "CNY"), busy = false, message = null,
                    onPreferencesChange = {}, onConfirm = {},
                )
            }
        }
        compose.onNodeWithContentDescription("汇总币种").performClick()
        val search = compose.onNodeWithContentDescription("搜索币种")
        search.performTextInput("美元")
        compose.onNodeWithText("美元 USD").assertIsDisplayed()
        compose.onNodeWithText("人民币 CNY").assertDoesNotExist()
        search.performTextReplacement("not-a-currency")
        compose.onNodeWithText("未找到匹配选项").assertIsDisplayed()
        compose.onNodeWithContentDescription("清空搜索").performClick()
        compose.onNodeWithText("未找到匹配选项").assertDoesNotExist()
        compose.onNodeWithText("人民币 CNY").assertIsDisplayed()
    }

    @Test fun preferencePressDoesNotHighlightTheRow() {
        var edgeY = 0
        compose.setContent { LedgerTheme {
            edgeY = with(LocalDensity.current) { 24.dp.roundToPx() }
            Box(Modifier.background(MaterialTheme.colorScheme.background).testTag("preferenceCard")) {
                GeneralPreferencesForm(AppPreferences(primaryCurrency = "CNY"), {}) { LockedReportingCurrency("CNY") }
            }
        } }
        val card = compose.onNodeWithTag("preferenceCard")
        val before = card.captureToImage().toPixelMap()
        compose.mainClock.autoAdvance = false
        val row = compose.onNodeWithContentDescription("语言")
        row.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(200)
        val pressed = card.captureToImage().toPixelMap()
        assertEquals(before[2, edgeY], pressed[2, edgeY])
        assertEquals(before[2, 2], pressed[2, 2])
        row.performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
    }

    @Composable
    private fun Content(
        busy: Boolean = false,
        onPreferencesChange: (AppPreferences) -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        LedgerTheme {
            val draft = AppPreferences(primaryCurrency = "CNY")
            GeneralSettingsContent(
                draft, busy, null, onPreferencesChange, onBack,
                onOptionsChange = { update -> onPreferencesChange(draft.copy(generalOptions = update(GeneralOptions()))) },
            )
        }
    }
}
