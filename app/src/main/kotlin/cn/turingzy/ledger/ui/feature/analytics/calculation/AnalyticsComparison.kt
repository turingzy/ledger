package cn.turingzy.ledger.ui.feature.analytics.calculation

import cn.turingzy.ledger.ui.component.picker.CalendarSelection
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * 计算给定日期范围对应的上一对比周期的日期区间。
 *
 * 若当前范围覆盖整月（起始为月初第一天且结束为月末最后一天），则按月份跨度向前推移等长月数；
 * 否则按天数向前推移等长天数。
 *
 * @param start 当前周期的起始日期。
 * @param end 当前周期的结束日期，不能早于 [start]。
 * @return 上一对比周期的 [CalendarSelection]。
 * @throws IllegalArgumentException 如果 [end] 早于 [start]。
 */
internal fun previousAnalyticsRange(start: LocalDate, end: LocalDate): CalendarSelection {
    require(!end.isBefore(start))
    if (start.dayOfMonth == 1 && end == YearMonth.from(end).atEndOfMonth()) {
        val months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(end)) + 1
        return CalendarSelection(start.minusMonths(months), start.minusDays(1))
    }
    val days = ChronoUnit.DAYS.between(start, end) + 1
    return CalendarSelection(start.minusDays(days), start.minusDays(1))
}
