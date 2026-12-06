package cn.turingzy.ledger.ui.feature.analytics.calendar

import cn.turingzy.ledger.ui.component.picker.sundayFirstColumn
import cn.turingzy.ledger.ui.feature.analytics.calculation.AnalyticsDay
import java.time.LocalDate
import java.time.YearMonth

/**
 * 消费日历展示所需的数据模型。
 *
 * @property cells 月历网格的单元格日期列表（包含周日首列对齐产生的占位 null）。
 * @property expenses 日期到当日支出金额（分）的映射（仅包含有支出的日期）。
 * @property levels 日期到支出笔数热力等级的映射，未记录支出的日期使用第一个色阶。
 */
internal data class ConsumptionCalendarData(
    val cells: List<LocalDate?>,
    val expenses: Map<LocalDate, Long>,
    val levels: Map<LocalDate, Int>,
) {
    /** 当月总支出（分）。 */
    val totalExpense: Long get() = expenses.values.sum()
}

/**
 * 聚合指定月份的消费日历展示数据。
 *
 * 计算该月份在以周日为首列的日历网格布局，筛选当月截止到今天的支出记录，
 * 根据每日支出笔数使用固定色阶，使不同月份的颜色可以直接对照。
 *
 * @param days 全量按日统计数据映射。
 * @param month 目标年月。
 * @param today 今日日期。
 * @return 构造完成的 [ConsumptionCalendarData]。
 */
internal fun consumptionCalendarData(days: Map<LocalDate, AnalyticsDay>, month: YearMonth, today: LocalDate): ConsumptionCalendarData {
    val monthDays = days.filterKeys { YearMonth.from(it) == month && it <= today }
    val expenses = monthDays.mapValues { it.value.expense }.filterValues { it > 0L }
    val levels = monthDays.filterValues { it.expenseCount > 0 }.mapValues { (_, day) ->
        when {
            day.expenseCount >= 6 -> 4
            day.expenseCount >= 5 -> 3
            day.expenseCount >= 3 -> 2
            else -> 1
        }
    }
    val leading = month.atDay(1).dayOfWeek.sundayFirstColumn()
    val count = ((leading + month.lengthOfMonth() + 6) / 7) * 7
    val cells = List(count) { index ->
        val day = index - leading + 1
        if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
    }
    return ConsumptionCalendarData(cells, expenses, levels)
}
