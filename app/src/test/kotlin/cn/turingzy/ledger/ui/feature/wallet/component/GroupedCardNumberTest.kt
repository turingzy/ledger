package cn.turingzy.ledger.ui.feature.wallet.component

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupedCardNumberTest {
    @Test
    fun onlyTheLastFourDigitsAreVisibleOutsideEditing() {
        assertEquals("", formatCardNumberForDisplay("", masked = true))
        assertEquals("0123", formatCardNumberForDisplay("0123", masked = true))
        assertEquals("**** **** **** 5678", formatCardNumberForDisplay("1234567812345678", masked = true))
        assertEquals("**** **** **** *** 6789", formatCardNumberForDisplay("1234567890123456789", masked = true))
        assertEquals("1234 5678 9012 345 6789", formatCardNumberForDisplay("1234567890123456789"))
    }

    @Test
    fun spacesDoNotMoveTheCursorToAnotherDigitDuringEditing() {
        val number = "0123456789012345678"
        for (length in 0..number.length) {
            val input = number.take(length)
            val result = GroupedCardNumber.filter(AnnotatedString(input))
            val displayed = result.text.text
            assertEquals(input, displayed.replace(" ", ""))
            assertEquals(input.takeLast(4), displayed.substringAfterLast(' '))
            assertEquals(formatCardNumberForDisplay(input), displayed)
            for (position in 0..displayed.length) {
                assertEquals(displayed.take(position).count(Char::isDigit), result.offsetMapping.transformedToOriginal(position))
            }
            for (position in 0..length) {
                val cursor = result.offsetMapping.originalToTransformed(position)
                assertTrue(cursor in 0..displayed.length)
                assertEquals(position, result.offsetMapping.transformedToOriginal(cursor))
            }
        }
    }
}
