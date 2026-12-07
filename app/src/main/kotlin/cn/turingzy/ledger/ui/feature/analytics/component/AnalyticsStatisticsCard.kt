package cn.turingzy.ledger.ui.feature.analytics.component

import cn.turingzy.ledger.ui.feature.analytics.AnalyticsUiState
import cn.turingzy.ledger.ui.feature.analytics.AnalyticsTransaction
import cn.turingzy.ledger.ui.feature.analytics.calculation.AnalyticsDay
import cn.turingzy.ledger.ui.feature.analytics.calculation.AnalyticsExpenseAverage
import cn.turingzy.ledger.ui.feature.analytics.calculation.analyticsExpenseAverage
import cn.turingzy.ledger.ui.feature.analytics.calculation.previousAnalyticsRange
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.component.base.SurfaceBase
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.picker.CalendarSelection
import cn.turingzy.ledger.ui.feature.analytics.sheet.AnalyticsTransactionSheet
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.uiClickable
import java.time.LocalDate

/** 收支概览中可查看账单的三个指标，结余包含两种交易。 */
private enum class OverviewMetric(val label: Int, val type: TransactionType?) {
    Expense(R.string.ui_expense, TransactionType.EXPENSE),
    Income(R.string.ui_income, TransactionType.INCOME),
    Balance(R.string.ui_balance, null),
}

/**
 * 统计概览卡片组件。
 *
 * 以 2x2 网格形式展示当前周期的总支出、总收入、结余以及平均支出（日均/月均/年均），
 * 并展示平均支出相对上期的环比变动率与趋势图标。
 *
 * @param state 统计成功状态。
 * @param days 按日统计数据映射。
 * @param modifier 修饰符。
 * @param transactions 看板账单，加载期间暂不可打开明细。
 */
@Composable
internal fun AnalyticsStatisticsCard(
    state: AnalyticsUiState.Success,
    days: Map<LocalDate, AnalyticsDay>,
    modifier: Modifier = Modifier,
    transactions: List<AnalyticsTransaction>? = null,
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val periodStart = state.periodStart
    val periodEnd = state.periodEnd
    var selectedMetric by remember(periodStart, periodEnd) { mutableStateOf<OverviewMetric?>(null) }
    val average = remember(state, days) {
        val previous = previousAnalyticsRange(state.periodStart, state.periodEnd)
        val previousExpense = state.comparison?.totalExpense ?: days.filterKeys { it >= previous.start && it <= previous.end }.values.sumOf { it.expense }
        analyticsExpenseAverage(state.timeScope, state.totalExpense, state.periodStart, state.periodEnd,
            previousExpense, state.comparison?.periodStart ?: previous.start, state.comparison?.periodEnd ?: previous.end)
    }
    DashboardCard(
        title = textResources.getString(cn.turingzy.ledger.R.string.ui_income_and_expenses),
        modifier = modifier,
    ) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap)) {
            StatisticsMetric(
                stringResource(OverviewMetric.Expense.label), state.totalExpense, Modifier.weight(1f),
                onClick = { selectedMetric = OverviewMetric.Expense }.takeIf { transactions != null },
            )
            StatisticsMetric(
                stringResource(OverviewMetric.Income.label), state.totalIncome, Modifier.weight(1f),
                onClick = { selectedMetric = OverviewMetric.Income }.takeIf { transactions != null },
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap)) {
            StatisticsMetric(
                stringResource(OverviewMetric.Balance.label), state.balance, Modifier.weight(1f),
                onClick = { selectedMetric = OverviewMetric.Balance }.takeIf { transactions != null },
            )
            StatisticsMetric(when (average.label) {
                "月均支出" -> textResources.getString(cn.turingzy.ledger.R.string.ui_monthly_average)
                "年均支出" -> textResources.getString(cn.turingzy.ledger.R.string.ui_yearly_average)
                else -> textResources.getString(cn.turingzy.ledger.R.string.ui_daily_average)
            }, average.amount, Modifier.weight(1f), average)
        }
    }
    val metric = selectedMetric
    if (metric != null && transactions != null) {
        val entries = remember(transactions, periodStart, periodEnd, metric) {
            transactions.filter {
                it.date in periodStart..periodEnd &&
                    when (metric.type) {
                        null -> it.type == TransactionType.EXPENSE || it.type == TransactionType.INCOME
                        else -> it.type == metric.type
                    }
            }
        }
        AnalyticsTransactionSheet(
            title = stringResource(metric.label),
            subtitle = CalendarSelection(periodStart, periodEnd).displayRange(),
            transactions = entries,
            onDismiss = { selectedMetric = null },
            summaryType = metric.type,
        )
    }
}

/**
 * 单个统计指标展示块。
 *
 * @param label 指标标签名（如“支出”、“收入”、“结余”、“日均支出”）。
 * @param amount 金额数值（分）。
 * @param modifier 修饰符。
 * @param average 平均支出指标扩展信息（用于展示环比变动与图标）。
 * @param onClick 打开当前指标的明细，提供回调时显示右箭头。
 */
@Composable
internal fun StatisticsMetric(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier,
    average: AnalyticsExpenseAverage? = null,
    background: Color = LedgerStyle.colors.chart.infoBackground,
    useGrouping: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = LedgerStyle.shapes.summaryCard
    val clickModifier = if (onClick == null) Modifier else {
        Modifier.clip(shape).uiClickable(kind = UiInteractionKind.Navigation, onClick = onClick)
    }
    SurfaceBase(modifier.fillMaxHeight().then(clickModifier), shape = shape, color = background) {
        Column(
            Modifier.padding(horizontal = LedgerStyle.spacing.medium, vertical = LedgerStyle.spacing.extraSmall),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.hairline),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontSize = LedgerStyle.typography.caption.fontSize, lineHeight = 14.sp, color = colors.onSurfaceVariant)
                if (onClick != null) {
                    val inset = (LedgerStyle.icons.default - LedgerStyle.icons.small) / 2
                    Icon(
                        MaterialSymbols.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(width = LedgerStyle.icons.default, height = LedgerStyle.icons.small)
                            .padding(horizontal = inset)
                            // ChevronRight 的矢量留白比眼睛图标宽约 5dp，向标签靠拢以对齐可见间距。
                            .offset(x = (-5).dp),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.extraSmall)) {
                AnalyticsAmountText(amount, Modifier.weight(1f), fontSize = LedgerStyle.typography.bodyMedium.fontSize, useGrouping = useGrouping)
                average?.takeIf { it.direction != 0 }?.let {
                    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
                    val color = if (it.direction > 0) colors.error else colors.tertiary
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.tiny)) {
                        Icon(
                            if (it.direction > 0) MaterialSymbols.TrendingUp else MaterialSymbols.TrendingDown,
                            if (it.direction > 0) textResources.getString(cn.turingzy.ledger.R.string.ui_increase) else textResources.getString(cn.turingzy.ledger.R.string.ui_decrease),
                            Modifier.size(LedgerStyle.icons.trend), tint = color,
                        )
                        Text(it.change.substringAfter(' '), fontSize = 9.sp, lineHeight = 11.sp, color = color, maxLines = 1)
                    }
                }
            }
        }
    }
}
