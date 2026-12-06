package cn.turingzy.ledger.model.settings

import kotlinx.serialization.Serializable

/** 统计页可独立排序和隐藏的卡片，声明顺序即默认顺序。 */
@Serializable
enum class AnalyticsChart { OVERVIEW, CATEGORY_BREAKDOWN, CUMULATIVE_EXPENSES, MONTHLY_CASHFLOW, TOP_TRANSACTIONS }

/** 独立保存顺序与隐藏状态，使重新显示的卡片回到原来的位置。 */
@Serializable
data class AnalyticsChartPreferences(
    val order: List<AnalyticsChart> = AnalyticsChart.entries,
    val hidden: Set<AnalyticsChart> = emptySet(),
) {
    /** 补齐备份或偏好中缺失的卡片，并保持已有卡片的相对顺序。 */
    fun normalized() = copy(order = (order + AnalyticsChart.entries).distinct())
}
