package cn.turingzy.ledger.ui.feature.analytics.calendar

import cn.turingzy.ledger.ui.feature.analytics.calculation.AnalyticsDay
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class ConsumptionCalendarDataTest {
    private val today = LocalDate.of(2026, 11, 14)

    @Test fun leapMonthUsesSundayFirstAndIncludesLeapDay() {
        val data = consumptionCalendarData(emptyMap(), YearMonth.of(2024, 2), today)
        assertEquals(35, data.cells.size)
        assertTrue(data.cells.take(4).all { it == null })
        assertEquals(LocalDate.of(2024, 2, 1), data.cells[4])
        assertEquals(LocalDate.of(2024, 2, 29), data.cells.filterNotNull().last())
        assertEquals(29, data.cells.filterNotNull().size)
        val sundayStart = consumptionCalendarData(emptyMap(), YearMonth.of(2026, 3), today)
        assertEquals(35, sundayStart.cells.size)
        assertEquals(LocalDate.of(2026, 3, 1), sundayStart.cells.first())
        assertEquals(42, consumptionCalendarData(emptyMap(), YearMonth.of(2026, 5), today).cells.size)
    }

    @Test fun summaryExcludesIncomeOtherMonthsAndFutureDates() {
        val month = YearMonth.from(today)
        val data = consumptionCalendarData(mapOf(
            month.atDay(1) to AnalyticsDay(100L, 99900L, expenseCount = 1),
            month.atDay(2) to AnalyticsDay(300L, expenseCount = 1),
            month.atDay(3) to AnalyticsDay(income = 12300L),
            today.plusDays(1) to AnalyticsDay(50000L, expenseCount = 6),
            month.atDay(1).minusDays(1) to AnalyticsDay(70000L, expenseCount = 6),
        ), month, today)
        assertEquals(400L, data.totalExpense)
        assertEquals(mapOf(month.atDay(1) to 100L, month.atDay(2) to 300L), data.expenses)
        assertFalse(data.levels.containsKey(today.plusDays(1)))
    }

    @Test fun heatLevelsFollowExpenseCountsRegardlessOfAmount() {
        val counts = listOf(0, 1, 2, 3, 4, 5, 6, 10)
        val days = counts.mapIndexed { index, count ->
            val amount = if (count == 1) 100_000L else count.toLong()
            today.minusDays(index.toLong()) to AnalyticsDay(amount, expenseCount = count)
        }.toMap()
        val data = consumptionCalendarData(days, YearMonth.from(today), today)
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 4, 4), days.keys.map { data.levels[it] ?: 0 })
    }

    @Test fun emptyMonthAndMaximumCentAmountAreSafe() {
        val empty = consumptionCalendarData(emptyMap(), YearMonth.from(today), today)
        assertEquals(0L, empty.totalExpense)
        assertTrue(empty.expenses.isEmpty())
        assertTrue(empty.levels.isEmpty())
        val maximum = consumptionCalendarData(
            mapOf(today to AnalyticsDay(Long.MAX_VALUE, expenseCount = 1)), YearMonth.from(today), today,
        )
        assertEquals(Long.MAX_VALUE, maximum.totalExpense)
        assertEquals(1, maximum.levels[today])
    }
}
