package cn.turingzy.ledger.ui.feature.analytics.component

import cn.turingzy.ledger.ui.feature.analytics.AnalyticsTimeScope
import cn.turingzy.ledger.ui.feature.analytics.calculation.AnalyticsDay
import cn.turingzy.ledger.ui.feature.analytics.calculation.analyticsRatio
import cn.turingzy.ledger.ui.feature.analytics.calculation.expensePaceChangeLabel
import cn.turingzy.ledger.ui.feature.analytics.calculation.expensePaceData
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.component.base.SurfaceBase
import cn.turingzy.ledger.ui.component.biz.LocalCurrencyBiz
import cn.turingzy.ledger.ui.component.biz.currencySymbolBiz
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import cn.turingzy.ledger.ui.component.MaterialSymbols
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.turingzy.ledger.util.toFormattedAmount
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * 累计支出进度趋势折线图组件。
 *
 * 绘制本期累计支出（红色实线带浅色渐变投影）与上期累计支出（虚线）的对比走势，
 * 支持点击与长按拖拽交互查看各时点的明细读数对比。
 *
 * @param days 按日统计数据映射。
 * @param scope 统计时间粒度。
 * @param start 当期起始日期。
 * @param end 当期结束日期。
 * @param today 今日日期。
 */
@Composable
internal fun ExpensePace(days: Map<LocalDate, AnalyticsDay>, scope: AnalyticsTimeScope, start: LocalDate, end: LocalDate, today: LocalDate) {
    val data = remember(days, scope, start, end, today) { expensePaceData(days, scope, start, end, today) }
    var selectedIndex by remember(data) { mutableStateOf<Int?>(null) }
    val currencySymbol = currencySymbolBiz(LocalCurrencyBiz.current)
    val colors = MaterialTheme.colorScheme
    val expenseColor = LedgerStyle.colors.expense
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = LedgerStyle.typography.chartLabel.fontSize, lineHeight = 12.sp, color = colors.onSurfaceVariant)
    val description = androidx.compose.ui.res.stringResource(cn.turingzy.ledger.R.string.analytics_expense_pace_description, start.toString(), end.toString())
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val canvasWidth = with(density) { maxWidth.toPx() }
        val left = with(density) { AnalyticsChartAxisWidth.toPx() }.coerceAtMost(canvasWidth * .40f)
        val labelWidth = (left - with(density) { LedgerStyle.spacing.tiny.toPx() }).coerceAtLeast(1f)
        val labels = (0..4).map { tick ->
            val amount = BigDecimal.valueOf(data.scale).multiply(BigDecimal.valueOf(tick.toLong())).divide(BigDecimal.valueOf(4), 0, RoundingMode.HALF_UP).longValueExact()
            measurer.measureChartAxisLabel(expenseAxisLabel(amount, currencySymbol), labelStyle, labelWidth)
        }
        val tickIndices = expensePaceTickIndices(data.dates.size, scope)
        val showAllMonths = scope == AnalyticsTimeScope.YEAR
        val right = canvasWidth
        val monthSlot = (right - left).coerceAtLeast(1f) / tickIndices.size.coerceAtLeast(1)
        val tickLabels = tickIndices.associateWith { index ->
            val text = expensePaceDateLabel(scope, data.dates[index])
            val label = measurer.measure(text, labelStyle)
            if (showAllMonths && label.size.width > monthSlot - 1f) {
                val scale = ((monthSlot - 1f) / label.size.width).coerceIn(0.1f, 1f)
                measurer.measure(text, labelStyle.copy(fontSize = labelStyle.fontSize * scale))
            } else label
        }
        fun select(x: Float) {
            if (data.current.isEmpty() || right <= left) return
            selectedIndex = (((x - left) / (right - left)) * (data.dates.size - 1))
                .roundToInt().coerceIn(data.current.indices)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            val readoutIndex = selectedIndex ?: data.current.lastIndex.takeIf { it >= 0 }
            if (readoutIndex != null) {
                ExpensePaceReadout(expensePaceReadoutDate(scope, data.dates[readoutIndex]), data.current[readoutIndex], data.previous[readoutIndex],
                    Modifier.fillMaxWidth().padding(start = with(density) { left.toDp() }))
            } else {
                Spacer(Modifier.height(18.dp))
            }
            Canvas(Modifier.fillMaxWidth().height(AnalyticsChartPlotHeight + 30.dp).semantics { contentDescription = description }
                .pointerInput(data, left, right) { detectTapGestures { select(it.x) } }
                .pointerInput(data, left, right) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { select(it.x) },
                        onDrag = { change, _ -> change.consume(); select(change.position.x) },
                    )
                }) {
                val top = 6.dp.toPx()
                val bottom = size.height - 24.dp.toPx()
                fun point(index: Int, value: Long): Offset = Offset(
                    if (data.dates.size == 1) (left + right) / 2 else left + (right - left) * index / (data.dates.size - 1),
                    bottom - (bottom - top) * analyticsRatio(value, data.scale),
                )
                drawChartGrid(top, bottom, left, right, colors.onSurfaceVariant, labels)
                val previous = data.previous.mapIndexed { index, value -> point(index, value) }
                val actual = data.current.mapIndexed { index, value -> point(index, value) }
                if (actual.size > 1) {
                    val upper = smoothChartPath(actual)
                    val shade = Path().apply {
                        addPath(upper)
                        lineTo(actual.last().x, bottom)
                        lineTo(actual.first().x, bottom)
                        close()
                    }
                    drawPath(shade, Brush.verticalGradient(listOf(expenseColor.copy(alpha = 0.08f), expenseColor.copy(alpha = 0.025f))))
                }
                val comparisonColor = colors.onSurface.copy(alpha = 0.65f)
                val dashed = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
                drawPath(smoothChartPath(previous), comparisonColor, style = dashed)
                if (previous.size == 1) drawCircle(comparisonColor, AnalyticsChartNodeRadius.toPx(), previous.first())
                drawPath(smoothChartPath(actual), expenseColor, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
                if (actual.size == 1) drawCircle(expenseColor, AnalyticsChartNodeRadius.toPx(), actual.first())
                selectedIndex?.let { index ->
                    val currentPoint = point(index, data.current[index])
                    drawLine(colors.onSurface.copy(alpha = 0.6f), Offset(currentPoint.x, top), Offset(currentPoint.x, bottom), 1.dp.toPx())
                    drawCircle(expenseColor, AnalyticsChartNodeRadius.toPx(), currentPoint)
                    drawCircle(comparisonColor, AnalyticsChartNodeRadius.toPx(), point(index, data.previous[index]))
                }
                // Keep the last tick visible and omit labels that collide at this width or font scale.
                val gap = 4.dp.toPx()
                var nextLabelLeft = right + gap
                tickIndices.asReversed().forEach { index ->
                    val label = tickLabels.getValue(index)
                    // Keep month labels in equal slots without insetting the plotted data or cursor.
                    val center = if (showAllMonths) left + (index + 0.5f) * monthSlot else point(index, 0L).x
                    val x = (center - label.size.width / 2f)
                        .coerceIn(left, (right - label.size.width).coerceAtLeast(left))
                    if (showAllMonths || x + label.size.width + gap <= nextLabelLeft) {
                        drawText(label, topLeft = Offset(x, bottom + 5.dp.toPx()))
                        nextLabelLeft = x
                    }
                }
            }
        }
    }

}

/**
 * 支出进度图表上方的数据读数胶囊指示条。
 *
 * @param dateLabel 日期文案。
 * @param current 本期金额（分）。
 * @param previous 上期金额（分）。
 * @param modifier 修饰符。
 */
@Composable
private fun ExpensePaceReadout(dateLabel: String, current: Long, previous: Long, modifier: Modifier = Modifier) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val currencySymbol = currencySymbolBiz(LocalCurrencyBiz.current)
    val colors = MaterialTheme.colorScheme
    val direction = current.compareTo(previous)
    val changeColor = when {
        previous == 0L || direction == 0 -> colors.onSurfaceVariant
        direction > 0 -> colors.error
        else -> colors.tertiary
    }
    SurfaceBase(color = analyticsChartInfoColor(), shape = LedgerStyle.shapes.chartTooltip,
        modifier = modifier.wrapContentWidth(Alignment.CenterHorizontally).height(18.dp).semantics {
            contentDescription = "$dateLabel，本期支出${current.toFormattedAmount(true, symbol = currencySymbol)}，上期支出${previous.toFormattedAmount(true, symbol = currencySymbol)}${if (previous > 0L) "，${expensePaceChangeLabel(current, previous)}" else ""}"
        }) {
        Row(Modifier.padding(horizontal = LedgerStyle.spacing.extraSmall), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.small)) {
            Text(dateLabel, fontSize = LedgerStyle.typography.chartLabel.fontSize, lineHeight = 12.sp, color = colors.onSurfaceVariant)
            Text("本期 ${current.toFormattedAmount(true, symbol = currencySymbol)}", fontSize = LedgerStyle.typography.chartLabel.fontSize, lineHeight = 12.sp,
                color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("上期 ${previous.toFormattedAmount(true, symbol = currencySymbol)}", fontSize = LedgerStyle.typography.chartLabel.fontSize, lineHeight = 12.sp,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (previous > 0L) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (direction != 0) Icon(
                        if (direction > 0) MaterialSymbols.TrendingUp else MaterialSymbols.TrendingDown,
                        if (direction > 0) textResources.getString(cn.turingzy.ledger.R.string.ui_increase) else textResources.getString(cn.turingzy.ledger.R.string.ui_decrease), Modifier.size(LedgerStyle.icons.trend), tint = changeColor,
                    )
                    Text(expensePaceChangeLabel(current, previous).removePrefix("增长 ").removePrefix("下降 "),
                        fontSize = LedgerStyle.typography.chartLabel.fontSize, lineHeight = 12.sp, color = changeColor, maxLines = 1)
                }
            }
        }
    }
}

/**
 * 将一组坐标点转换为平滑的三次贝塞尔曲线路径。
 *
 * @param points 坐标点列表。
 * @return 构造好的贝塞尔曲线 [Path]。
 */
internal fun smoothChartPath(points: List<Offset>): Path = Path().apply {
    if (points.isNotEmpty()) moveTo(points.first().x, points.first().y)
    points.zipWithNext().forEach { (from, to) ->
        val middle = (from.x + to.x) / 2
        cubicTo(middle, from.y, middle, to.y, to.x, to.y)
    }
}

/**
 * 格式化支出 Y 轴刻度标签金额。
 *
 * @param cents 金额（分）。
 * @param currencySymbol 货币符号。
 * @return 刻度文本（如 "¥100" 或 "¥2.5k"）。
 */
internal fun expenseAxisLabel(cents: Long, currencySymbol: String = "¥"): String {
    if (cents < 100_000L) return cents.toFormattedAmount(showSymbol = true, symbol = currencySymbol).removeSuffix(".00")
    val thousands = BigDecimal.valueOf(cents).divide(BigDecimal.valueOf(100_000L), 2, RoundingMode.HALF_UP)
    return "$currencySymbol${thousands.stripTrailingZeros().toPlainString()}k"
}

/** 长刻度金额按可用宽度缩小，使绘图区宽度不随范围变化。 */
internal fun TextMeasurer.measureChartAxisLabel(text: String, style: TextStyle, width: Float): TextLayoutResult {
    val label = measure(text, style)
    return if (label.size.width > width) {
        measure(text, style.copy(fontSize = style.fontSize * (width / label.size.width)))
    } else label
}

/** 刻度文字在纵轴栏内靠左，横线从纵轴栏右侧的绘图区开始。 */
internal fun DrawScope.drawChartGrid(top: Float, bottom: Float, left: Float, right: Float, color: Color, labels: List<TextLayoutResult>) {
    val lineColor = color.copy(alpha = .35f)
    for (tick in 0..AnalyticsChartGridIntervals) {
        val y = bottom - (bottom - top) * tick / AnalyticsChartGridIntervals
        drawLine(lineColor, Offset(left, y), Offset(right, y), .7.dp.toPx())
        if (tick % 2 == 0) {
            val label = labels[tick / 2]
            drawText(label, topLeft = Offset(0f, y - label.size.height / 2f))
        }
    }
}

/**
 * 计算支出进度图表 X 轴刻度标签展示的索引列表，避免密集重叠。
 *
 * @param count 总点数。
 * @param scope 统计时间粒度。
 * @return 抽样后的索引列表。
 */
internal fun expensePaceTickIndices(count: Int, scope: AnalyticsTimeScope? = null): List<Int> {
    if (count <= 0) return emptyList()
    if (scope == AnalyticsTimeScope.YEAR || count <= 7) return (0 until count).toList()
    val minimumStep = (count - 1 + 4) / 5
    val step = listOf(1, 2, 3, 5, 7, 10).firstOrNull { it >= minimumStep } ?: ((minimumStep + 9) / 10 * 10)
    return (0 until count step step).toList()
}

/**
 * 获取支出进度读数提示框中的日期文本。
 *
 * @param scope 统计时间粒度。
 * @param date 目标日期。
 * @return 格式化后的日期文本。
 */
internal fun expensePaceReadoutDate(scope: AnalyticsTimeScope, date: LocalDate): String = when (scope) {
    AnalyticsTimeScope.YEAR, AnalyticsTimeScope.ALL -> expensePaceDateLabel(scope, date)
    else -> "${date.monthValue}.${date.dayOfMonth}"
}

/**
 * 获取支出进度图表 X 轴上展示的日期标签文本。
 *
 * @param scope 统计时间粒度。
 * @param date 目标日期。
 * @return 对应的轴标签文案（如 "周一"、"1月"、"2026"、"11.22"）。
 */
internal fun expensePaceDateLabel(scope: AnalyticsTimeScope, date: LocalDate): String = when (scope) {
    AnalyticsTimeScope.WEEK -> listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[date.dayOfWeek.value - 1]
    AnalyticsTimeScope.YEAR -> "${date.monthValue}月"
    AnalyticsTimeScope.ALL -> date.year.toString()
    else -> "${date.monthValue}.${date.dayOfMonth}"
}
