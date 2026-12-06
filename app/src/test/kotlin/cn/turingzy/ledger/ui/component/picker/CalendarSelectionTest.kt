package cn.turingzy.ledger.ui.component.picker

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarSelectionTest {
    @Test
    fun weekCrossesYearAndIncludesSundayThroughSaturday() {
        val week = range("2025-12-28", "2026-01-03")
        assertEquals(week, CalendarSelection.week(week.start))
        assertEquals(week, CalendarSelection.week(date("2026-01-01")))
        assertEquals(week, CalendarSelection.week(week.end))
        assertEquals(range("2026-01-04", "2026-01-10"), CalendarSelection.week(date("2026-01-04")))
    }

    @Test
    fun sameYearRangeShowsYearOnceAndPadsDates() {
        assertEquals("2026 11.01-12.01", range("2026-11-01", "2026-12-01").displayRange())
    }

    @Test
    fun crossYearRangeKeepsBothYears() {
        assertEquals("2026 12.28-2027 01.03", range("2026-12-28", "2027-01-03").displayRange())
    }

    @Test
    fun monthAndYearPresetsIncludeTheEntirePeriod() {
        assertEquals(range("2028-02-01", "2028-02-29"), CalendarSelection.month(YearMonth.of(2028, 2)))
        assertEquals(range("2028-01-01", "2028-12-31"), CalendarSelection.year(2028))
    }

    private fun date(value: String) = LocalDate.parse(value)
    private fun range(start: String, end: String) = CalendarSelection(date(start), date(end))
}
