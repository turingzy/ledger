package cn.turingzy.ledger.ui.interaction

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import cn.turingzy.ledger.model.settings.GeneralOptions
import cn.turingzy.ledger.ui.LocalGeneralOptions
import cn.turingzy.ledger.ui.component.base.ButtonBase
import cn.turingzy.ledger.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

class UiInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun repeatedClicksAreSuppressedWithoutStaleCallbacksOrDuplicateHaptics() {
        var now = 0L
        val clock = { now }
        val calls = mutableListOf<String>()
        val haptics = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { haptics.add(hapticFeedbackType) }
        }
        var label by mutableStateOf("first")
        compose.setContent {
            CompositionLocalProvider(LocalUiInteractionClock provides clock, LocalHapticFeedback provides feedback) {
                LedgerTheme {
                    ButtonBase("选择", { calls.add(label) }, interaction = UiInteractionKind.Selection)
                }
            }
        }
        compose.onNodeWithText("选择").performClick().performClick()
        compose.runOnIdle {
            assertEquals(listOf("first"), calls)
            assertEquals(listOf(HapticFeedbackType.TextHandleMove), haptics)
            label = "latest"
        }
        compose.onNodeWithText("选择").performClick()
        compose.runOnIdle {
            assertEquals(1, calls.size)
            now = 350L
        }
        compose.onNodeWithText("选择").performClick()
        compose.runOnIdle {
            assertEquals(listOf("first", "latest"), calls)
            assertEquals(2, haptics.size)
        }
    }

    @Test
    fun disabledVibrationKeepsSelectionActionsWorking() {
        var enabled by mutableStateOf(false)
        var calls = 0
        var haptics = 0
        var now = 0L
        val clock = { now }
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { haptics++ }
        }
        compose.setContent {
            CompositionLocalProvider(
                LocalGeneralOptions provides GeneralOptions(hapticFeedback = enabled),
                LocalUiInteractionClock provides clock,
                LocalHapticFeedback provides feedback,
            ) {
                LedgerTheme {
                    ButtonBase("选择", { calls++ }, interaction = UiInteractionKind.Selection)
                }
            }
        }
        val choice = compose.onNodeWithText("选择")
        choice.performClick()
        compose.runOnIdle {
            assertEquals(1, calls)
            assertEquals(0, haptics)
            enabled = true
            now = 500L
        }
        choice.performClick()
        compose.runOnIdle {
            assertEquals(2, calls)
            assertEquals(1, haptics)
        }
    }

    @Test
    fun aQuickTapShowsFeedbackAndThenRestoresItsBackground() {
        compose.setContent { LedgerTheme { ButtonBase("按钮", {}, Modifier.testTag("quick")) } }
        val target = compose.onNodeWithTag("quick")
        val before = target.captureToImage().toPixelMap()
        compose.mainClock.autoAdvance = false
        try {
            target.performTouchInput { down(center); up() }
            compose.mainClock.advanceTimeBy(80)
            val pressed = target.captureToImage().toPixelMap()
            assertNotEquals(before[before.width / 2, 3], pressed[pressed.width / 2, 3])
            compose.mainClock.advanceTimeBy(400)
            val released = target.captureToImage().toPixelMap()
            assertEquals(before[before.width / 2, 3], released[released.width / 2, 3])
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
