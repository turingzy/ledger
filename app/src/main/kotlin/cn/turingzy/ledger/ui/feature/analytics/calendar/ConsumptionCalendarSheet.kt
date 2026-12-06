package cn.turingzy.ledger.ui.feature.analytics.calendar

import cn.turingzy.ledger.ui.feature.analytics.AnalyticsDashboardState
import cn.turingzy.ledger.ui.feature.analytics.AnalyticsTransactionRows
import cn.turingzy.ledger.ui.feature.bill.BillViewModel
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsScreen
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsViewModel
import cn.turingzy.ledger.ui.feature.bill.sheet.RecordCreateSheet
import cn.turingzy.ledger.ui.component.navigation.LocalBottomBarContentPadding
import cn.turingzy.ledger.ui.feature.analytics.component.analyticsChartInfoColor
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.transaction.DateFilterType
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.component.biz.LocalCurrencyBiz
import cn.turingzy.ledger.ui.component.biz.MissingExchangeRateNoticeBiz
import cn.turingzy.ledger.ui.component.picker.PeriodPickerSheet
import cn.turingzy.ledger.ui.component.picker.PeriodPickerPill
import cn.turingzy.ledger.ui.component.picker.PeriodSeries
import cn.turingzy.ledger.ui.component.picker.periodLabel
import cn.turingzy.ledger.ui.component.picker.MonthGridWeekdays
import cn.turingzy.ledger.ui.component.picker.sundayFirstColumn
import cn.turingzy.ledger.ui.component.biz.currencySymbolBiz
import cn.turingzy.ledger.ui.component.base.*
import cn.turingzy.ledger.ui.component.biz.AmountSizeBiz
import cn.turingzy.ledger.ui.component.biz.AmountTextBiz
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberUiEvent
import cn.turingzy.ledger.ui.interaction.uiSelectable
import cn.turingzy.ledger.ui.component.biz.TransactionRowDividerBiz
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.util.toFormattedAmount
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** 在分析页上叠加消费日历，并在日历上打开交易详情或指定日期的录入表单。 */
@Composable
internal fun ConsumptionCalendarSheet(
    dashboard: AnalyticsDashboardState,
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    billViewModel: BillViewModel,
) {
    val transactionViewModel: TransactionDetailsViewModel = hiltViewModel(key = "consumptionCalendarDetails")
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var recordEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    val recordDate = recordEpoch?.let(LocalDate::ofEpochDay)
    CompositionLocalProvider(LocalCurrencyBiz provides dashboard.currency) {
        ConsumptionCalendarContent(
            dashboard = dashboard,
            initialMonth = initialMonth,
            onDismiss = {
                transactionViewModel.selectTransaction(null)
                onDismiss()
            },
            onRecordTransaction = { recordEpoch = it.toEpochDay() },
            billViewModel = billViewModel,
            transactionViewModel = transactionViewModel,
            snackbarHostState = snackbarHostState,
        )
        if (recordDate != null) {
            RecordCreateSheet(
                date = recordDate,
                onDismiss = { recordEpoch = null },
                viewModel = billViewModel,
                transactionViewModel = transactionViewModel,
            )
        } else {
            TransactionDetailsScreen(
                onLoadFailure = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
                viewModel = transactionViewModel,
            )
        }
    }
}

/**
 * 消费日历界面的内容布局。
 *
 * @param dashboard 看板统计数据状态。
 * @param initialMonth 初始展示年月。
 * @param onDismiss 关闭弹窗的回调。
 * @param modifier 修饰符。
 * @param today 今日日期。
 * @param onRecordTransaction 在选中日期记账的回调。
 * @param onTransactionClick 点击未绑定账单操作的交易行时的回调。
 * @param billViewModel 处理批量账单操作的状态。
 * @param transactionViewModel 交易详情与编辑状态。
 * @param snackbarHostState 账单操作失败时的消息状态。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsumptionCalendarContent(
    dashboard: AnalyticsDashboardState,
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    onRecordTransaction: (LocalDate) -> Unit = {},
    onTransactionClick: (Long) -> Unit = {},
    billViewModel: BillViewModel? = null,
    transactionViewModel: TransactionDetailsViewModel? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val months = remember(initialMonth) { PeriodSeries(DateFilterType.MONTH, initialMonth.atDay(1)) }
    val pagerState = key(initialMonth) {
        rememberPagerState(initialPage = months.indexOf(initialMonth.atDay(1))) { months.size }
    }
    val settledPage = pagerState.settledPage
    val monthStart = months.dateAt(settledPage)
    val currentMonthStart = today.withDayOfMonth(1)
    val initialDate = if (monthStart == currentMonthStart) today else monthStart
    var selectedEpoch by rememberSaveable(monthStart) { mutableLongStateOf(initialDate.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpoch).takeIf { it.withDayOfMonth(1) == monthStart } ?: initialDate
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val daysByMonth = remember(dashboard.days) {
        dashboard.days.entries.groupBy { YearMonth.from(it.key) }
            .mapValues { (_, days) -> days.associate { it.key to it.value } }
    }
    val month = YearMonth.from(monthStart)
    val monthDays = daysByMonth[month].orEmpty()
    val data = remember(monthDays, month, today) { consumptionCalendarData(monthDays, month, today) }
    val entries = remember(dashboard.transactions, selectedDate) {
        dashboard.transactions.filter { it.date == selectedDate && it.type == TransactionType.EXPENSE }
    }
    val dayFormatter = remember(configuration) { DateTimeFormatter.ofPattern(if (configuration.locales[0].language == "en") "MMM d" else "M月d日", configuration.locales[0]) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val listState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dismiss = rememberSheetDismiss(sheetState, onDismiss)
    val sheetHeight = configuration.screenHeightDp.dp * 0.86f
    ModalBottomSheetBase(dismiss::onHidden, sheetState, modifier) {
        Column(Modifier.fillMaxWidth().height(sheetHeight)) {
            BottomSheetHeaderBase(
                closeDescription = textResources.getString(R.string.ui_close_spending_calendar),
                onClose = dismiss::close,
            ) {
                Text(textResources.getString(R.string.ui_spending_calendar), style = LedgerStyle.typography.detailPageTitle)
            }
            Box(Modifier.weight(1f)) {
                CompositionLocalProvider(LocalBottomBarContentPadding provides 0.dp) {
                    AnalyticsTransactionRows(
                        transactions = entries,
                        timeText = { it.time?.format(timeFormatter).orEmpty() },
                        viewModel = billViewModel,
                        transactionViewModel = transactionViewModel,
                        snackbarHostState = snackbarHostState,
                        onTransactionClick = onTransactionClick,
                    ) { transactionRow ->
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(
                                Modifier.fillMaxSize().testTag("consumptionCalendarList"),
                                state = listState,
                                contentPadding = PaddingValues(
                                    start = LedgerStyle.spacing.pageHorizontal,
                                    end = LedgerStyle.spacing.pageHorizontal,
                                    top = LedgerStyle.spacing.sectionGap,
                                    bottom = LedgerStyle.spacing.block + LocalBottomBarContentPadding.current,
                                ),
                            ) {
                                if (!dashboard.amountsAvailable) {
                                    item(key = "missing_rates") {
                                        MissingExchangeRateNoticeBiz(Modifier.padding(vertical = LedgerStyle.spacing.block))
                                    }
                                } else {
                                    item(key = "calendar") {
                                        HorizontalPager(
                                            state = pagerState,
                                            modifier = Modifier.fillMaxWidth().animateContentSize().testTag("consumptionCalendarMonth"),
                                            verticalAlignment = Alignment.Top,
                                        ) { page ->
                                            val cardStart = months.dateAt(page)
                                            val cardMonth = YearMonth.from(cardStart)
                                            // 下方明细只在卡片吸附后切换，拖动中仍保留原日期。
                                            val isSettled = page == settledPage
                                            val cardDays = daysByMonth[cardMonth].orEmpty()
                                            val cardData = remember(cardDays, cardMonth, today) {
                                                if (isSettled) data else consumptionCalendarData(cardDays, cardMonth, today)
                                            }
                                            ConsumptionMonthCard(
                                                month = cardMonth,
                                                data = cardData,
                                                selectedDate = when {
                                                    isSettled -> selectedDate
                                                    cardStart == currentMonthStart -> today
                                                    else -> cardStart
                                                },
                                                today = today,
                                                currency = dashboard.currency,
                                                onOpenPicker = { if (page == pagerState.settledPage) showPicker = true },
                                                onSelect = { if (page == pagerState.settledPage) selectedEpoch = it.toEpochDay() },
                                            )
                                        }
                                    }
                                    item(key = "day") {
                                        SectionHeaderBase(
                                            title = textResources.getString(R.string.calendar_day_count, selectedDate.format(dayFormatter), entries.size),
                                            variant = SectionHeaderVariantBase.Supporting,
                                            modifier = Modifier.padding(top = LedgerStyle.spacing.section, bottom = LedgerStyle.spacing.medium),
                                            actions = { AmountTextBiz(data.expenses[selectedDate] ?: 0L, dashboard.currency, size = AmountSizeBiz.Small) },
                                        )
                                    }
                                    if (entries.isEmpty()) item(key = "empty") {
                                        when {
                                            dashboard.loading -> EmptyStateBase(title = textResources.getString(R.string.ui_loading_transactions))
                                            else -> ConsumptionCalendarEmptyState(onRecord = { onRecordTransaction(selectedDate) })
                                        }
                                    }
                                    itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                                        Column {
                                            if (index > 0) TransactionRowDividerBiz()
                                            transactionRow(entry, index == 0, index == entries.lastIndex)
                                        }
                                    }
                                }
                            }
                            SnackbarHost(
                                snackbarHostState,
                                Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBottomBarContentPadding.current),
                            )
                        }
                    }
                }
            }
        }
        if (showPicker) {
            val selectMonth = rememberUiEvent<LocalDate>(
                { date ->
                    pagerState.requestScrollToPage(months.indexOf(date))
                    showPicker = false
                },
                UiInteractionKind.Selection,
            )
            PeriodPickerSheet(
                DateFilterType.MONTH, monthStart, { showPicker = false },
                { _, date -> selectMonth(date) }, showViewSelector = false,
            )
        }
    }
}

/** 将月支出、日历网格和热力图例作为整张卡片显示。 */
@Composable
private fun ConsumptionMonthCard(
    month: YearMonth,
    data: ConsumptionCalendarData,
    selectedDate: LocalDate,
    today: LocalDate,
    currency: String,
    onOpenPicker: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val colors = LedgerStyle.colors
    CardBase(
        modifier = Modifier.testTag("consumptionCalendarMonthCard"),
        shape = LedgerStyle.shapes.summaryCard,
        outlined = true,
        contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.cardPadding, vertical = LedgerStyle.spacing.medium),
        contentSpacing = LedgerStyle.spacing.inlineGap,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PeriodPickerPill(
                text = periodLabel(DateFilterType.MONTH, month.atDay(1)),
                onClick = onOpenPicker,
                background = colors.background,
                description = textResources.getString(R.string.ui_select_month),
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    textResources.getString(R.string.calendar_month_expense, month.monthValue).trim(),
                    style = LedgerStyle.typography.calendarMonthLabel, color = colors.textSecondary,
                )
                AmountTextBiz(data.totalExpense, currency, textStyle = LedgerStyle.typography.calendarMonthAmount)
            }
        }
        ConsumptionMonthGrid(data, selectedDate, today, onSelect)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.extraSmall, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(textResources.getString(R.string.ui_less), style = LedgerStyle.typography.chartLabel, color = colors.textSecondary)
            (0..4).forEach { level ->
                Box(Modifier.size(LedgerStyle.spacing.medium).background(calendarHeatColor(level), LedgerStyle.shapes.indicator))
            }
            Text(textResources.getString(R.string.ui_more), style = LedgerStyle.typography.chartLabel, color = colors.textSecondary)
        }
    }
}

/**
 * 消费日历的月度网格组件。
 *
 * @param data 消费日历计算数据（单元格、金额、等级）。
 * @param selectedDate 当前选中的日期。
 * @param today 今日日期。
 * @param onSelect 点击选中日期时的回调。
 */
@Composable
private fun ConsumptionMonthGrid(
    data: ConsumptionCalendarData,
    selectedDate: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val currencySymbol = currencySymbolBiz(LocalCurrencyBiz.current)
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            MonthGridWeekdays.map(textResources::getString).forEachIndexed { index, label ->
                val highlighted = today.dayOfWeek.sundayFirstColumn() == index
                Text(label, Modifier.weight(1f).padding(vertical = 5.dp).semantics { selected = highlighted }, fontSize = LedgerStyle.typography.label.fontSize, lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    color = if (highlighted) colors.tertiary else colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        data.cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                week.forEach { date ->
                    if (date == null) Spacer(Modifier.weight(1f).aspectRatio(1.25f))
                    else {
                        val level = data.levels[date] ?: 0
                        val selected = date == selectedDate
                        val future = date > today
                        val color = if (level >= 3) colors.onPrimary else colors.onSurface
                        Box(Modifier.weight(1f).aspectRatio(1.25f).clip(RoundedCornerShape(9.dp))
                            .background(calendarHeatColor(level).copy(alpha = if (future) 0.35f else 1f))
                            .then(if (selected) Modifier.border(1.5.dp, colors.tertiary, RoundedCornerShape(9.dp)) else Modifier)
                            .uiSelectable(selected = selected, enabled = !future, onClick = { onSelect(date) })
                            .semantics { contentDescription = "$date，支出${(data.expenses[date] ?: 0L).toFormattedAmount(true, symbol = currencySymbol)}" },
                            contentAlignment = Alignment.Center) {
                            Text(date.dayOfMonth.toString(), fontSize = LedgerStyle.typography.bodySmall.fontSize, lineHeight = 16.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = color.copy(alpha = if (future) 0.35f else 1f))
                            if (date == today) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                                .size(3.dp).background(colors.error, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 根据消费热力等级获取对应的单元格背景色彩。
 *
 * @param level 支出笔数色阶索引（0~4，对应 0、1~2、3~4、5、6 笔及以上）。
 * @return 对应的背景 [Color]。
 */
@Composable
private fun calendarHeatColor(level: Int): Color {
    val colors = MaterialTheme.colorScheme
    val base = analyticsChartInfoColor()
    if (colors.surface.luminance() < 0.5f) return when (level) {
        0 -> base
        1 -> lerp(base, colors.tertiary, 0.18f)
        2 -> lerp(base, colors.tertiary, 0.40f)
        3 -> lerp(base, colors.tertiary, 0.70f)
        else -> colors.tertiary
    }
    return when (level) {
        0 -> base
        1 -> lerp(colors.surface, colors.tertiary, 0.35f)
        2 -> lerp(colors.surface, colors.tertiary, 0.85f)
        3 -> lerp(colors.tertiary, colors.onSurface, 0.32f)
        else -> lerp(colors.tertiary, colors.onSurface, 0.55f)
    }
}
