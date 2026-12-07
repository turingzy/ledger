package cn.turingzy.ledger.ui.feature.analytics.component

import cn.turingzy.ledger.ui.feature.analytics.AnalyticsTransaction
import cn.turingzy.ledger.ui.feature.analytics.calculation.AnalyticsDay
import cn.turingzy.ledger.ui.feature.analytics.calculation.analyticsRatio
import cn.turingzy.ledger.ui.feature.analytics.calculation.monthlyAnalytics
import cn.turingzy.ledger.ui.feature.analytics.sheet.AnalyticsTransactionSheet
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.component.base.SurfaceBase
import cn.turingzy.ledger.ui.component.biz.LocalCurrencyBiz
import cn.turingzy.ledger.ui.component.biz.currencySymbolBiz
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.core.animateFloatAsState
import cn.turingzy.ledger.util.toFormattedAmount
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/**
 * 月度现金流走势卡片。
 *
 * 包含卡片标题、图例说明（收入/支出双柱状图与结余折线图）以及横向滑动的月度现金流混合图表。
 *
 * @param days 按日统计数据映射。
 * @param month 当前选中的基准年月。
 * @param modifier 修饰符。
 * @param transactions 全量分析交易列表（用于弹出查看月份账单明细）。
 */
@Composable
internal fun MonthlyCashflowCard(days: Map<LocalDate, AnalyticsDay>, month: YearMonth, modifier: Modifier = Modifier, transactions: List<AnalyticsTransaction> = emptyList()) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val colors = LedgerStyle.colors
    DashboardCard(
        title = textResources.getString(cn.turingzy.ledger.R.string.ui_monthly_cash_flow),
        modifier = modifier,
        headerActions = {
            CashflowLegend(textResources.getString(cn.turingzy.ledger.R.string.ui_expense), colors.expense)
            CashflowLegend(textResources.getString(cn.turingzy.ledger.R.string.ui_income), colors.income)
            CashflowLegend(textResources.getString(cn.turingzy.ledger.R.string.ui_balance), colors.balance, line = true)
        },
    ) {
        MonthlyCashflow(days, month, transactions)
    }
}

/**
 * 现金流图例项组件。
 *
 * @param label 图例文案。
 * @param color 图例标识颜色。
 * @param line 是否绘制折线节点样式（默认 false 绘制方块色块）。
 */
@Composable
private fun CashflowLegend(label: String, color: Color, line: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (line) Canvas(Modifier.size(width = 20.dp, height = 11.dp)) {
            drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), 1.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color, 3.dp.toPx(), center)
        } else Box(Modifier.size(9.dp).background(color, RoundedCornerShape(1.dp)))
        Text(label, fontSize = LedgerStyle.typography.label.fontSize, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * 月度现金流混合图表视图组件。
 *
 * 渲染连续月份的收入与支出双柱状图，并在上方绘制结余走势折线。
 * 支持横向滚动、点击/拖动月份高亮并显示月度汇总信息卡，点击信息卡可打开该月交易明细。
 *
 * @param days 按日统计数据。
 * @param month 目标基准月份。
 * @param transactions 交易明细列表。
 */
@Composable
private fun MonthlyCashflow(days: Map<LocalDate, AnalyticsDay>, month: YearMonth, transactions: List<AnalyticsTransaction>) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val currencySymbol = currencySymbolBiz(LocalCurrencyBiz.current)
    val months = remember(days, month) { monthlyAnalytics(days, month) }
    var selectedMonth by remember(month) { mutableStateOf<YearMonth?>(null) }
    var showDetails by remember(month) { mutableStateOf(false) }
    val focus = months.map { item -> animateFloatAsState(if (selectedMonth == null || selectedMonth == item.month) 1f else 0.22f, label = "month focus").value }
    val colors = MaterialTheme.colorScheme
    val flowColors = LedgerStyle.colors
    val selected = months.firstOrNull { it.month == selectedMonth }
    if (selected != null && showDetails) {
        AnalyticsTransactionSheet("${selected.month.year}年${selected.month.monthValue}月账单",
            null,
            transactions.filter { YearMonth.from(it.date) == selected.month }, { showDetails = false; selectedMonth = null })
    }
    val maximum = months.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(100L)
    val minimum = minOf(0L, months.minOf { it.balance })
    val scroll = rememberScrollState()
    LaunchedEffect(selectedMonth, scroll.isScrollInProgress, showDetails) {
        if (selectedMonth != null && !scroll.isScrollInProgress && !showDetails) {
            delay(5000)
            selectedMonth = null
        }
    }
    LaunchedEffect(months.size, month) { scroll.scrollTo(scroll.maxValue) }
    BoxWithConstraints(Modifier.fillMaxWidth()
        .testTag("monthlyCashflowViewport")
        .chartSelectionBoundary { selectedMonth = null }
        .pointerInput(Unit) { detectTapGestures { selectedMonth = null } },
    ) {
        val viewportWidth = maxWidth
        val slot = viewportWidth / 6
        val slotPx = with(LocalDensity.current) { slot.toPx() }
        val viewportPx = with(LocalDensity.current) { maxWidth.toPx() }
        LaunchedEffect(scroll, slotPx, months) {
            var wasMoving = false
            snapshotFlow { Triple(scroll.value, scroll.isScrollInProgress, scroll.maxValue) }.collect { (offset, moving, maximumOffset) ->
                if (moving || wasMoving) {
                    monthlyCashflowFocusIndex(offset, maximumOffset, viewportPx, slotPx, months.size)?.let { index ->
                        selectedMonth = months[index].month
                    }
                }
                wasMoving = moving
            }
        }
        Box {
            Column(Modifier.horizontalScroll(scroll)) {
                Canvas(Modifier.width(slot * months.size).height(AnalyticsChartPlotHeight + 6.dp).semantics { contentDescription = textResources.getString(cn.turingzy.ledger.R.string.ui_monthly_income_expenses_and_balance) }.pointerInput(months, slotPx) {
                    detectTapGestures { point ->
                        val tappedMonth = months[(point.x / slotPx).toInt().coerceIn(months.indices)].month
                        selectedMonth = tappedMonth.takeUnless { it == selectedMonth }
                    }
                }) {
                    val plotTop = 6.dp.toPx()
                    val plotBottom = size.height
                    fun balanceY(amount: Long): Float {
                        val ratio = BigDecimal.valueOf(amount).subtract(BigDecimal.valueOf(minimum))
                            .divide(BigDecimal.valueOf(maximum).subtract(BigDecimal.valueOf(minimum)), 6, RoundingMode.HALF_UP).toFloat()
                        return plotTop + (plotBottom - plotTop) * (1f - ratio)
                    }
                    val width = size.width / months.size
                    // The signed balance range must not lift the columns off their zero baseline.
                    fun barY(amount: Long) = plotBottom - (plotBottom - plotTop) * analyticsRatio(amount, maximum)
                    for (tick in 0..AnalyticsChartGridIntervals) {
                        val gridY = plotTop + (plotBottom - plotTop) * tick / AnalyticsChartGridIntervals
                        drawLine(
                            colors.onSurfaceVariant.copy(alpha = AnalyticsGridLineAlpha),
                            Offset(0f, gridY), Offset(size.width, gridY), AnalyticsGridLineThickness.toPx(),
                        )
                    }
                    val points = months.mapIndexed { index, item ->
                        val x = width * (index + 0.5f)
                        val barWidth = width * 0.23f
                        listOf(item.income to flowColors.income.copy(alpha = 0.4f), item.expense to flowColors.expense.copy(alpha = 0.85f)).forEachIndexed { bar, (amount, color) ->
                            drawRoundRect(color.copy(alpha = color.alpha * focus[index]), Offset(x + (bar - 1) * barWidth, barY(amount)),
                                Size(barWidth, (plotBottom - barY(amount)).coerceAtLeast(0f)), CornerRadius(2.dp.toPx()))
                        }
                        Offset(x, balanceY(item.balance))
                    }
                    points.zipWithNext().forEachIndexed { index, (from, to) ->
                        drawLine(colors.primary.copy(alpha = minOf(focus[index], focus[index + 1])), from, to,
                            1.7.dp.toPx(), cap = StrokeCap.Round)
                    }
                    points.forEachIndexed { index, point ->
                        drawCircle(colors.primary.copy(alpha = focus[index]),
                            (if (months[index].month == selectedMonth) 4.5.dp else AnalyticsChartNodeRadius).toPx(), point)
                    }

                }
                Row {
                    months.forEachIndexed { index, item ->
                        Box(
                            Modifier.width(slot).height(24.dp).clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null,
                            ) { selectedMonth = item.month.takeUnless { it == selectedMonth } }
                                .semantics { contentDescription = "${item.month.year}年${item.month.monthValue}月"; this.selected = selectedMonth == item.month }
                                .padding(top = 5.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Text(
                                if (index == 0 || item.month.monthValue == 1) "${item.month.year}.${item.month.monthValue}" else "${item.month.monthValue}月",
                                fontSize = LedgerStyle.typography.chartLabel.fontSize, lineHeight = 12.sp, color = colors.onSurfaceVariant, maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (selected != null) {
                val summaryWidth = minOf(132.dp, viewportWidth)
                val visibleX = slot * (months.indexOf(selected) + 0.5f) - with(LocalDensity.current) { scroll.value.toDp() }
                val summaryX = (visibleX - summaryWidth / 2).coerceIn(0.dp, viewportWidth - summaryWidth)
                SurfaceBase(onClick = { showDetails = true }, shape = RoundedCornerShape(10.dp),
                    color = LedgerStyle.colors.chart.infoBackground,
                    modifier = Modifier.offset(x = summaryX, y = 4.dp).width(summaryWidth)
                        .semantics { contentDescription = "${selected.month.year}年${selected.month.monthValue}月收支汇总" },
                ) {
                    Column(Modifier.padding(horizontal = 7.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("${selected.month.year}年${selected.month.monthValue}月", fontSize = LedgerStyle.typography.label.fontSize, lineHeight = 14.sp, color = colors.onSurfaceVariant)
                        Spacer(Modifier.height(3.dp))
                        CashflowSummary(textResources.getString(cn.turingzy.ledger.R.string.ui_income), selected.income.toFormattedAmount(true, symbol = currencySymbol))
                        CashflowSummary(textResources.getString(cn.turingzy.ledger.R.string.ui_expense), selected.expense.toFormattedAmount(true, symbol = currencySymbol))
                        CashflowSummary(textResources.getString(cn.turingzy.ledger.R.string.ui_net_balance), selected.balance.toFormattedAmount(true, symbol = currencySymbol))
                    }
                }
            }
        }
    }
}

/**
 * 根据横向滚动偏移量计算当前聚焦的月份索引。
 *
 * @param offset 当前滚动偏移量像素值。
 * @param maximumOffset 最大可滚动偏移量像素值。
 * @param viewportWidth 可见视口宽度。
 * @param slotWidth 每个月份槽位的宽度。
 * @param monthCount 月份总数量。
 * @return 当前聚焦的月份索引，若参数不合法则返回 null。
 */
internal fun monthlyCashflowFocusIndex(offset: Int, maximumOffset: Int, viewportWidth: Float, slotWidth: Float, monthCount: Int): Int? {
    if (slotWidth <= 0f || monthCount <= 0) return null
    if (maximumOffset > 0) {
        return (offset.coerceIn(0, maximumOffset).toFloat() / maximumOffset * (monthCount - 1)).roundToInt()
    }
    return ((offset + viewportWidth / 2) / slotWidth).toInt().coerceIn(0, monthCount - 1)
}

/**
 * 月度现金流汇总卡片中的单项数值条目。
 *
 * @param label 标签名称（如“收入”、“支出”、“结余”）。
 * @param value 格式化后的金额文本。
 * @param modifier 修饰符。
 */
@Composable
private fun CashflowSummary(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium)) {
        Text(label, Modifier.weight(1f), fontSize = LedgerStyle.typography.label.fontSize, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = LedgerStyle.typography.label.fontSize, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
