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
            lightColorScheme(primary = IosBlue, error = IosRed, tertiary = IosGreen),
            darkColorScheme(primary = Color(0xFF30B0C7), error = Color(0xFFFF9500), tertiary = IosPurple),
        )
        schemes.forEach { scheme ->
            val colors = semanticColors(scheme)
            assertEquals(scheme.error, colors.transaction(TransactionType.EXPENSE))
            assertEquals(scheme.tertiary, colors.transaction(TransactionType.INCOME))
            assertEquals(IosYellow, colors.transaction(TransactionType.TRANSFER))
            assertEquals(scheme.scrim, colors.onTransaction(TransactionType.TRANSFER))
            assertEquals(colors.expense, colors.expenseChange(increased = true))
            assertEquals(colors.income, colors.expenseChange(increased = false))
        }
    }

    @Test
    fun swappingIncomeAndExpensesPreservesTransferAndDestructiveColors() {
        val scheme = lightColorScheme(error = IosRed, tertiary = IosGreen)
        val normal = semanticColors(scheme)
        val swapped = semanticColors(scheme, swapIncomeExpense = true)

        assertEquals(normal.copy(expense = normal.income, income = normal.expense), swapped)
    }

    @Test
    fun chartInfoBackgroundKeepsLightAndDarkSurfaceSeparation() {
        val light = lightColorScheme(surface = Color.White, surfaceVariant = SurfaceVariantLight)
        val dark = darkColorScheme(surface = SurfaceDark, surfaceVariant = SurfaceVariantDark)
        val lightInfo = semanticColors(light).chartInfoBackground
        assertTrue(lightInfo.luminance() < light.surface.luminance())
        assertTrue(lightInfo.luminance() > light.surfaceVariant.luminance())
        assertEquals(dark.surfaceVariant, semanticColors(dark).chartInfoBackground)
    }
}
