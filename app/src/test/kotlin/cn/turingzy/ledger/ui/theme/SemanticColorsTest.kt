package cn.turingzy.ledger.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import cn.turingzy.ledger.model.transaction.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticColorsTest {
    @Test
    fun transactionColorsFollowTheSuppliedThemeWithoutLosingTheirMeaning() {
        val schemes = listOf(
            lightColorScheme(primary = Blue500, error = Red600, tertiary = Green500),
            darkColorScheme(primary = Color(0xFF30B0C7), error = Color(0xFFFF9500), tertiary = Violet500),
        )
        schemes.forEach { scheme ->
            val colors = semanticColors(scheme)
            assertEquals(scheme.error, colors.transaction(TransactionType.EXPENSE))
            assertEquals(scheme.tertiary, colors.transaction(TransactionType.INCOME))
            assertEquals(Amber300, colors.transaction(TransactionType.TRANSFER))
            assertEquals(scheme.scrim, colors.onTransaction(TransactionType.TRANSFER))
        }
    }

    @Test
    fun swappingIncomeAndExpensesPreservesTransferAndDestructiveColors() {
        val scheme = lightColorScheme(error = Red600, tertiary = Green500)
        val normal = semanticColors(scheme)
        val swapped = semanticColors(scheme, swapIncomeExpense = true)

        assertEquals(normal.copy(expense = normal.income, income = normal.expense), swapped)
    }

    @Test
    fun chartInfoBackgroundKeepsLightAndDarkSurfaceSeparation() {
        val light = lightColorScheme(surface = Color.White, surfaceVariant = Neutral100)
        val dark = darkColorScheme(surface = Neutral900, surfaceVariant = Neutral800)
        val lightInfo = semanticColors(light).chart.infoBackground
        assertTrue(lightInfo.luminance() < light.surface.luminance())
        assertTrue(lightInfo.luminance() > light.surfaceVariant.luminance())
        assertEquals(dark.surfaceVariant, semanticColors(dark).chart.infoBackground)
    }
}
