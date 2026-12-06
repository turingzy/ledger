package cn.turingzy.ledger.ui.component.picker

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * 日历日期区间选区模型。
 *
 * 表示一段由起止日期构成的连续时间范围，提供区间包含判定及按年/月/周快速构建等功能。
 *
 * @property start 区间起始日期（闭区间）。
 * @property end 区间结束日期（闭区间），必须不早于 [start]。
 */
internal data class CalendarSelection(val start: LocalDate, val end: LocalDate) {
    init {
        require(!end.isBefore(start))
    }

    /**
     * 判断指定日期是否落在当前选区范围内。
     *
     * @param date 待检测的日期。
     * @return 若位于闭区间 [start, end] 内则返回 true，否则返回 false。
     */
    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    /**
     * 格式化输出用于界面展示的日期区间文本。
     *
     * 同年格式为 "yyyy MM.dd-MM.dd"，跨年格式为 "yyyy MM.dd-yyyy MM.dd"。
     */
    fun displayRange(separator: String = "-"): String {
        val startLabel = start.format(RANGE_START_FORMAT)
        val endLabel = end.format(if (start.year == end.year) RANGE_END_FORMAT else RANGE_START_FORMAT)
        return "$startLabel$separator$endLabel"
    }

    companion object {
        private val RANGE_START_FORMAT = DateTimeFormatter.ofPattern("yyyy MM.dd")
        private val RANGE_END_FORMAT = DateTimeFormatter.ofPattern("MM.dd")

        /**
         * 创建指定年份全年的选区（1月1日至12月31日）。
         *
         * @param year 年份。
         */
        fun year(year: Int): CalendarSelection =
            CalendarSelection(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))

        /**
         * 创建包含指定日期的完整周选区（周日至周六）。
         *
         * @param date 目标日期。
         */
        fun week(date: LocalDate): CalendarSelection {
            val start = weekStart(date)
            return CalendarSelection(start, start.plusDays(6))
        }

        /**
         * 创建指定月份全月的选区（当月1日至当月末日）。
         *
         * @param month 目标年月。
         */
        fun month(month: YearMonth): CalendarSelection = CalendarSelection(month.atDay(1), month.atEndOfMonth())
    }
}
