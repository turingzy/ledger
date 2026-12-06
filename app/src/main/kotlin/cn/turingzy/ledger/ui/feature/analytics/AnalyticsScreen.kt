package cn.turingzy.ledger.ui.feature.analytics

import cn.turingzy.ledger.model.settings.AnalyticsChartPreferences

import cn.turingzy.ledger.ui.feature.analytics.component.AnalyticsChartInteractionHost
import cn.turingzy.ledger.ui.feature.analytics.component.AnalyticsDashboardCards
import cn.turingzy.ledger.ui.feature.analytics.calculation.analyticsDisplayRange
import cn.turingzy.ledger.ui.feature.analytics.calendar.ConsumptionCalendarSheet
import cn.turingzy.ledger.ui.component.base.ScrollTitleContainerBase
import cn.turingzy.ledger.ui.component.biz.LocalCurrencyBiz
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import cn.turingzy.ledger.ui.component.base.PageFrameBase
import cn.turingzy.ledger.ui.component.base.PrimaryPageHeaderBase
import androidx.compose.material3.Text
import cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton
import cn.turingzy.ledger.ui.component.navigation.LocalBottomBarContentPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import cn.turingzy.ledger.ui.feature.bill.BillViewModel
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsScreen
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.model.transaction.DateFilterType
import cn.turingzy.ledger.ui.component.picker.CalendarSelection
import cn.turingzy.ledger.ui.component.picker.LedgerDatePickerDialog
import cn.turingzy.ledger.ui.component.input.SegmentedControl
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.picker.PeriodPickerSheet
import cn.turingzy.ledger.ui.component.picker.PeriodNavigationArrow
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberUiAction
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.R
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * 自定义日期区间选择时的端点类型。
 */
private enum class AnalyticsDateEndpoint { START, END }

/**
 * 统计分析屏幕。
 *
 * @param modifier 修饰符。
 * @param viewModel 统计分析主 ViewModel。
 * @param dashboardViewModel 统计看板 ViewModel。
 */
@Composable
fun AnalyticsScreen(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel(),
    dashboardViewModel: AnalyticsDashboardViewModel = hiltViewModel(),
    chartPreferencesViewModel: AnalyticsChartPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dashboard by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val chartPreferences by chartPreferencesViewModel.preferences.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val billViewModel: BillViewModel = hiltViewModel()
    val transactionViewModel: TransactionDetailsViewModel = hiltViewModel(key = "analyticsTopTransactionDetails")
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var calendarMonth by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.runtime.CompositionLocalProvider(LocalAnalyticsBillViewModel provides billViewModel) {
        AnalyticsContent(
            uiState = uiState,
            onTimeScopeChange = viewModel::setTimeScope,
            onNavigatePeriod = viewModel::navigatePeriod,
            onSelectPeriod = viewModel::selectPeriod,
            onSelectRange = viewModel::selectRange,
            onCategoryTypeChange = viewModel::setCategoryType,
            modifier = modifier,
            dashboard = dashboard,
            chartPreferences = chartPreferences,
            selectedPeriod = selectedPeriod,
            onTransactionClick = transactionViewModel::selectTransaction,
            snackbarHostState = snackbarHostState,
            onOpenCalendar = { calendarMonth = YearMonth.from(it).toString() },
        )
    }
    calendarMonth?.let { month ->
        ConsumptionCalendarSheet(
            dashboard = dashboard,
            initialMonth = YearMonth.parse(month),
            onDismiss = { calendarMonth = null },
            billViewModel = billViewModel,
        )
    }
    TransactionDetailsScreen(
        onLoadFailure = { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } },
        viewModel = transactionViewModel,
    )
}

/**
 * 统计分析界面的内容布局。
 *
 * @param uiState 当前统计分析状态。
 * @param onTimeScopeChange 时间范围粒度改变回调。
 * @param onNavigatePeriod 前后周期导航步进回调（如 -1 表示上一期，1 表示下一期）。
 * @param modifier 修饰符。
 * @param onSelectPeriod 选中特定周期起始日期的回调。
 * @param onSelectRange 自定义区间选中的回调（起始日期与结束日期）。
 * @param dashboard 看板数据状态。
 * @param chartPreferences 图表顺序与显示偏好。
 * @param onCategoryTypeChange 收支类别类型切换回调（支出/收入）。
 * @param onOpenCalendar 打开消费日历回调。
 * @param selectedPeriod 首批数据就绪前显示的周期选择。
 * @param onTransactionClick 打开榜单账单的回调。
 * @param snackbarHostState 用于显示账单详情加载失败提示。
 */
@Composable
internal fun AnalyticsContent(
    uiState: AnalyticsUiState,
    onTimeScopeChange: (AnalyticsTimeScope) -> Unit,
    onNavigatePeriod: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onSelectPeriod: (LocalDate) -> Unit = {},
    onSelectRange: (LocalDate, LocalDate) -> Unit = { _, _ -> },
    dashboard: AnalyticsDashboardState = AnalyticsDashboardState(),
    chartPreferences: AnalyticsChartPreferences? = AnalyticsChartPreferences(),
    onCategoryTypeChange: (cn.turingzy.ledger.model.category.CategoryType) -> Unit = {},
    onOpenCalendar: (LocalDate) -> Unit = {},
    selectedPeriod: AnalyticsPeriod? = null,
    onTransactionClick: (Long) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    var showPeriodPicker by rememberSaveable { mutableStateOf(false) }
    var dateEndpoint by rememberSaveable { mutableStateOf<AnalyticsDateEndpoint?>(null) }
    val bottomBarPadding = LocalBottomBarContentPadding.current
    val today = LocalDate.now()
    val state = uiState as? AnalyticsUiState.Success
    val pendingPeriod = selectedPeriod ?: AnalyticsPeriod(AnalyticsTimeScope.MONTH, today)
    val scope = state?.timeScope ?: pendingPeriod.scope
    val range = when {
        state != null -> CalendarSelection(state.periodStart, state.periodEnd)
        scope == AnalyticsTimeScope.ALL -> pendingPeriod.customSelection
        else -> pendingPeriod.selection
    }
    val currency = state?.currency ?: LocalCurrencyBiz.current
    val title = textResources.getString(R.string.ui_analytics)
    val scrollState = rememberScrollState()
    androidx.compose.runtime.CompositionLocalProvider(LocalCurrencyBiz provides currency) {
        AnalyticsChartInteractionHost {
            PageFrameBase(modifier) {
                ScrollTitleContainerBase(
                    title = title,
                    scrollOffset = { scrollState.value },
                    onScrollToTop = { scrollState.animateScrollTo(0) },
                ) { scrollModifier ->
                    Column(
                        scrollModifier.fillMaxSize().verticalScroll(scrollState)
                            .padding(
                                start = LedgerStyle.spacing.pageHorizontal,
                                end = LedgerStyle.spacing.pageHorizontal,
                                top = LedgerStyle.spacing.extraSmall,
                                bottom = bottomBarPadding + LedgerStyle.spacing.block,
                            ),
                        verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.labelGap),
                    ) {
                        PrimaryPageHeaderBase(title = title) {
                            TopBarIconButton(
                                imageVector = MaterialSymbols.CalendarMonth,
                                contentDescription = textResources.getString(R.string.ui_spending_calendar),
                                onClick = rememberUiAction(
                                    { onOpenCalendar(minOf(range?.end ?: today, today)) },
                                    UiInteractionKind.Navigation,
                                ),
                            )
                        }
                        AnalyticsTimeScopeSelector(scope, onTimeScopeChange)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = LedgerStyle.spacing.extraSmall),
                            horizontalArrangement = Arrangement.spacedBy(
                                if (scope == AnalyticsTimeScope.ALL) 16.dp else 0.dp,
                                Alignment.CenterHorizontally,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (scope == AnalyticsTimeScope.ALL) {
                                if (range == null) {
                                    Text(textResources.getString(R.string.ui_all), style = LedgerStyle.typography.sectionTitle)
                                } else {
                                    AnalyticsRangeDate(
                                        range.start, textResources.getString(R.string.ui_select_analytics_start_date), { dateEndpoint = AnalyticsDateEndpoint.START },
                                    )
                                    Text("～", fontSize = LedgerStyle.typography.sectionTitle.fontSize, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    AnalyticsRangeDate(
                                        range.end, textResources.getString(R.string.ui_select_analytics_end_date), { dateEndpoint = AnalyticsDateEndpoint.END },
                                    )
                                }
                            } else {
                                PeriodNavigationArrow(false, { onNavigatePeriod(-1) })
                                Text(
                                    state?.periodDisplay ?: range?.analyticsDisplayRange().orEmpty(),
                                    Modifier.weight(1f).semantics { contentDescription = textResources.getString(R.string.ui_select_analytics_period) }
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = rememberUiAction({ showPeriodPicker = true }, UiInteractionKind.Navigation)
                                        ).padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = LedgerStyle.typography.sectionTitle.fontSize, fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                )
                                PeriodNavigationArrow(true, { onNavigatePeriod(1) })
                            }
                        }
                        chartPreferences?.let {
                            AnalyticsDashboardCards(state, dashboard, onCategoryTypeChange, it, onTransactionClick)
                        }
                    }
                }
                SnackbarHost(
                    snackbarHostState,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBarPadding),
                )
            }
        }
        if (range != null) {
            val pickerType = when (scope) {
                AnalyticsTimeScope.WEEK -> DateFilterType.WEEK
                AnalyticsTimeScope.MONTH -> DateFilterType.MONTH
                AnalyticsTimeScope.YEAR -> DateFilterType.YEAR
                else -> null
            }
            if (showPeriodPicker && pickerType != null) {
                PeriodPickerSheet(
                    type = pickerType, initialDate = range.start,
                    onDismiss = { showPeriodPicker = false }, onSelect = { _, date -> onSelectPeriod(date) },
                    showViewSelector = false,
                )
            }
            val endpoint = dateEndpoint
            if (endpoint != null && scope == AnalyticsTimeScope.ALL) {
                LedgerDatePickerDialog(
                    initialDate = if (endpoint == AnalyticsDateEndpoint.START) range.start else range.end,
                    onDismiss = { dateEndpoint = null },
                    onConfirm = { date ->
                        if (endpoint == AnalyticsDateEndpoint.START) {
                            onSelectRange(date, maxOf(date, range.end))
                        } else {
                            onSelectRange(minOf(range.start, date), date)
                        }
                        dateEndpoint = null
                    },
                )
            }
        }
    }
}

/**
 * 自定义区间模式下的日期点击文本。
 *
 * @param date 展示的日期。
 * @param description 无障碍语义描述。
 * @param onClick 点击事件回调。
 * @param modifier 修饰符。
 */
@Composable
private fun AnalyticsRangeDate(
    date: LocalDate,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("yyyy MM.dd") }
    Text(
        date.format(formatter),
        modifier.semantics { contentDescription = description }.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null, onClick = rememberUiAction(onClick, UiInteractionKind.Navigation),
        ).padding(vertical = LedgerStyle.spacing.extraSmall),
        fontSize = LedgerStyle.typography.sectionTitle.fontSize, color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
    )
}

/**
 * 统计时间粒度分段选择器（周、月、年、全部）。
 *
 * @param currentScope 当前选中的时间粒度。
 * @param onScopeSelected 选择时间粒度时的回调。
 * @param modifier 修饰符。
 */
@Composable
fun AnalyticsTimeScopeSelector(
    currentScope: AnalyticsTimeScope,
    onScopeSelected: (AnalyticsTimeScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    val scopes = listOf(AnalyticsTimeScope.WEEK, AnalyticsTimeScope.MONTH, AnalyticsTimeScope.YEAR, AnalyticsTimeScope.ALL)
    var selectedScope by remember(currentScope) { mutableStateOf(currentScope) }
    SegmentedControl(
        labels = listOf(textResources.getString(cn.turingzy.ledger.R.string.ui_week), textResources.getString(cn.turingzy.ledger.R.string.ui_month), textResources.getString(cn.turingzy.ledger.R.string.ui_year), textResources.getString(cn.turingzy.ledger.R.string.ui_all)),
        selectedIndex = scopes.indexOf(selectedScope).coerceAtLeast(0),
        onSelect = { selectedScope = scopes[it]; onScopeSelected(scopes[it]) },
        modifier = modifier.fillMaxWidth(), emphasizeSelection = false,
    )
}
