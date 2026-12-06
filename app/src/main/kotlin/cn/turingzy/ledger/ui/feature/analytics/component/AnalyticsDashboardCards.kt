package cn.turingzy.ledger.ui.feature.analytics.component

import cn.turingzy.ledger.ui.feature.analytics.AnalyticsDashboardState
import cn.turingzy.ledger.ui.feature.analytics.AnalyticsUiState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.settings.AnalyticsChart
import cn.turingzy.ledger.model.settings.AnalyticsChartPreferences
import cn.turingzy.ledger.ui.component.base.CardBase
import cn.turingzy.ledger.ui.component.base.LoadingSkeletonBlock
import cn.turingzy.ledger.ui.component.base.rememberShowLoadingSkeleton
import cn.turingzy.ledger.ui.component.biz.MissingExchangeRateNoticeBiz
import cn.turingzy.ledger.ui.theme.LedgerStyle
import java.time.LocalDate
import java.time.YearMonth

/** 统计图表数据节点圆点半径。 */
internal val AnalyticsChartNodeRadius = 3.dp
/** 统计图表绘图区标准高度。 */
internal val AnalyticsChartPlotHeight = 170.dp
/** 余额走势和累计支出图共用的纵轴刻度栏宽度。 */
internal val AnalyticsChartAxisWidth = 40.dp
/** 统计图表网格间隔数。 */
internal const val AnalyticsChartGridIntervals = 8
/** 收支与结余网格线和榜单分割线的线宽。 */
internal val AnalyticsGridLineThickness = 0.7.dp
/** 收支与结余网格线和榜单分割线的前景色透明度。 */
internal const val AnalyticsGridLineAlpha = 0.35f

/**
 * 统计看板卡片列表容器。
 *
 * 根据设置中的显示顺序渲染统计图表。
 *
 * @param state 当前周期的统计分析状态。
 * @param dashboard 全局统计看板数据状态。
 * @param onCategoryTypeChange 分类收支类型变更回调。
 * @param preferences 图表的显示状态和顺序。
 * @param onTransactionClick 打开单笔账单的回调。
 */
@Composable
internal fun AnalyticsDashboardCards(
    state: AnalyticsUiState.Success?,
    dashboard: AnalyticsDashboardState,
    onCategoryTypeChange: (CategoryType) -> Unit,
    preferences: AnalyticsChartPreferences,
    onTransactionClick: (Long) -> Unit,
) {
    val visibleCharts = preferences.order.filterNot { it in preferences.hidden }
    if (visibleCharts.isEmpty()) return
    val dashboardReady = !dashboard.loading && state?.currency == dashboard.currency
    val showSkeleton = rememberShowLoadingSkeleton(state == null || !dashboardReady)
    if (state?.amountsAvailable == false || (dashboardReady && !dashboard.amountsAvailable)) {
        MissingExchangeRateNoticeBiz()
        return
    }
    val firstDashboardChart = visibleCharts.firstOrNull {
        it == AnalyticsChart.CUMULATIVE_EXPENSES || it == AnalyticsChart.MONTHLY_CASHFLOW
    }
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap)) {
        visibleCharts.forEach { chart ->
            key(chart) {
                when (chart) {
                    AnalyticsChart.OVERVIEW -> if (state != null && (state.comparison != null || dashboardReady)) {
                        AnalyticsStatisticsCard(
                            state,
                            if (dashboardReady) dashboard.days else emptyMap(),
                            transactions = dashboard.transactions.takeIf { dashboardReady },
                        )
                    } else if (showSkeleton) {
                        AnalyticsOverviewSkeleton()
                    }
                    AnalyticsChart.CATEGORY_BREAKDOWN -> if (state != null) {
                        AnalyticsCategoryShareCard(state, onCategoryTypeChange)
                    }
                    AnalyticsChart.CUMULATIVE_EXPENSES -> if (state != null && dashboardReady) {
                        DashboardCard(stringResource(R.string.ui_cumulative_expenses)) {
                            ExpensePace(dashboard.days, state.timeScope, state.periodStart, state.periodEnd, today)
                        }
                    } else if (showSkeleton && chart == firstDashboardChart) {
                        AnalyticsChartSkeleton()
                    }
                    AnalyticsChart.MONTHLY_CASHFLOW -> if (state != null && dashboardReady) {
                        MonthlyCashflowCard(
                            dashboard.days,
                            YearMonth.from(minOf(state.periodEnd, today)),
                            modifier = Modifier.testTag("analyticsMonthlyCashflowCard"),
                            transactions = dashboard.transactions,
                        )
                    } else if (showSkeleton && chart == firstDashboardChart) {
                        AnalyticsChartSkeleton()
                    }
                    AnalyticsChart.TOP_TRANSACTIONS -> if (state != null) {
                        AnalyticsTopTransactionsCard(state, onTransactionClick)
                    }
                }
            }
        }
    }
}

/** 概览占位复用真实卡片的四宫格与间距。 */
@Composable
private fun AnalyticsOverviewSkeleton() {
    CardBase(shape = LedgerStyle.shapes.summaryCard, outlined = true) {
        LoadingSkeletonBlock(Modifier.width(84.dp).height(14.dp))
        repeat(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap)) {
                repeat(2) {
                    LoadingSkeletonBlock(Modifier.weight(1f).height(42.dp), LedgerStyle.shapes.control)
                }
            }
        }
    }
}

/** 保留图表的高度与网格轮廓，数据到达后直接替换绘图区。 */
@Composable
private fun AnalyticsChartSkeleton() {
    val loading = stringResource(R.string.ui_loading_statistics)
    CardBase(
        modifier = Modifier.semantics {
            contentDescription = loading
            liveRegion = LiveRegionMode.Polite
        },
        shape = LedgerStyle.shapes.summaryCard,
        outlined = true,
    ) {
        LoadingSkeletonBlock(Modifier.width(98.dp).height(14.dp))
        Column(
            Modifier.fillMaxWidth().height(AnalyticsChartPlotHeight).padding(start = AnalyticsChartAxisWidth),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(5) { LoadingSkeletonBlock(Modifier.fillMaxWidth().height(1.dp)) }
        }
    }
}

/**
 * 统计看板卡片的标题行和内容区使用固定间距，内容区可独立设置间距。
 *
 * @param title 卡片标题。
 * @param modifier 修饰符。
 * @param contentSpacing 内容区内部的纵向间距。
 * @param headerActions 标题右侧的控件或图例。
 * @param shape 卡片的外部形状。
 * @param content 卡片内部内容。
 */
@Composable
internal fun DashboardCard(
    title: String,
    modifier: Modifier = Modifier,
    contentSpacing: androidx.compose.ui.unit.Dp = LedgerStyle.spacing.sectionGap,
    headerActions: @Composable RowScope.() -> Unit = {},
    shape: Shape = LedgerStyle.shapes.summaryCard,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardBase(
        modifier,
        shape = shape,
        outlined = true,
        contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.cardPadding, vertical = LedgerStyle.spacing.medium),
        contentSpacing = LedgerStyle.spacing.sectionGap,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        ) {
            AnalyticsCardTitle(title, Modifier.weight(1f))
            headerActions()
        }
        Column(verticalArrangement = Arrangement.spacedBy(contentSpacing), content = content)
    }
}

/**
 * 统计卡片统一标题组件。
 *
 * @param title 标题文案。
 * @param modifier 修饰符。
 */
@Composable
internal fun AnalyticsCardTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier, style = MaterialTheme.typography.titleMedium.copy(
        fontSize = LedgerStyle.typography.body.fontSize, lineHeight = 20.sp, fontWeight = FontWeight.Normal,
    ), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * 获取统计图表中信息提示浮层或高亮气泡的背景颜色。
 *
 * @return 对应的背景 [Color]。
 */
@Composable
internal fun analyticsChartInfoColor(): Color {
    return LedgerStyle.colors.chartInfoBackground
}
