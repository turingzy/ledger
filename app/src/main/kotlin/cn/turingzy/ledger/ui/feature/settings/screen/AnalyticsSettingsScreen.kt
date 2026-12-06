package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.settings.AnalyticsChart
import cn.turingzy.ledger.model.settings.AnalyticsChartPreferences
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.ListRowBase
import cn.turingzy.ledger.ui.component.base.ListRowDividerBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderVariantBase
import cn.turingzy.ledger.ui.component.input.CompactSwitch
import cn.turingzy.ledger.ui.feature.analytics.AnalyticsChartPreferencesViewModel
import cn.turingzy.ledger.ui.feature.settings.SettingsGroup
import cn.turingzy.ledger.ui.feature.settings.component.SettingsReorderGroup
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.theme.LedgerTheme
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 统计图表排序和显示共用一个设置页面及保存失败提示。 */
@Composable
internal fun AnalyticsSettingsScreen(
    onBack: () -> Unit,
    viewModel: AnalyticsChartPreferencesViewModel,
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    AnalyticsSettingsContent(preferences, onBack, viewModel::setVisible, viewModel::reorder, saveFailed)
    if (saveFailed) {
        BaseAlertDialog(
            onDismissRequest = viewModel::dismissError,
            text = { Text(stringResource(R.string.analytics_settings_save_failed)) },
            onConfirm = viewModel::dismissError,
            showCancel = false,
            confirmLabel = stringResource(R.string.ui_ok),
        )
    }
}

/** 在同一滚动页面中分别提供图表拖动排序和显示开关。 */
@Composable
private fun AnalyticsSettingsContent(
    preferences: AnalyticsChartPreferences?,
    onBack: () -> Unit,
    onVisibilityChange: (AnalyticsChart, Boolean) -> Unit,
    onReorder: (List<AnalyticsChart>) -> Unit,
    saveFailed: Boolean = false,
) {
    SettingsSubpageScaffold(title = stringResource(R.string.analytics_settings), onBack = onBack) {
        if (preferences == null) return@SettingsSubpageScaffold
        val titles = AnalyticsChart.entries.associateWith { stringResource(it.titleRes) }
        val scrollState = rememberScrollState()
        var viewportTop by remember { mutableFloatStateOf(0f) }
        Column(
            Modifier.fillMaxSize().onGloballyPositioned { viewportTop = it.positionInRoot().y }
                .settingsPageScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        ) {
            SectionHeaderBase(
                stringResource(R.string.analytics_chart_visibility),
                variant = SectionHeaderVariantBase.Supporting,
            )
            SettingsGroup {
                preferences.order.forEachIndexed { index, chart ->
                    val title = titles.getValue(chart)
                    if (index > 0) ListRowDividerBase(startInset = LedgerStyle.spacing.rowHorizontal)
                    ListRowBase(
                        headline = { Text(title, style = LedgerStyle.typography.settingsRowTitle) },
                        contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.rowHorizontal),
                        trailing = {
                            CompactSwitch(
                                checked = chart !in preferences.hidden,
                                onCheckedChange = { onVisibilityChange(chart, it) },
                                modifier = Modifier.semantics { contentDescription = title },
                            )
                        },
                    )
                }
            }
            SectionHeaderBase(
                stringResource(R.string.analytics_chart_order),
                variant = SectionHeaderVariantBase.Supporting,
            )
            SettingsReorderGroup(
                items = preferences.order,
                title = titles::getValue,
                onReorder = onReorder,
                saveFailed = saveFailed,
                scrollState = scrollState,
                viewportTop = viewportTop,
            )
        }
    }
}

private val AnalyticsChart.titleRes: Int
    @StringRes get() = when (this) {
        AnalyticsChart.OVERVIEW -> R.string.ui_income_and_expenses
        AnalyticsChart.CATEGORY_BREAKDOWN -> R.string.ui_category_breakdown
        AnalyticsChart.CUMULATIVE_EXPENSES -> R.string.ui_cumulative_expenses
        AnalyticsChart.MONTHLY_CASHFLOW -> R.string.ui_monthly_cash_flow
        AnalyticsChart.TOP_TRANSACTIONS -> R.string.ui_top_transactions
    }

@Preview(showBackground = true)
@Composable
private fun AnalyticsSettingsPreview() {
    LedgerTheme {
        AnalyticsSettingsContent(AnalyticsChartPreferences(), {}, { _, _ -> }, {})
    }
}
