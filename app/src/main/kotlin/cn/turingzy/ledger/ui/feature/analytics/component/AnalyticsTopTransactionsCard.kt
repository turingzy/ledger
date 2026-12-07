package cn.turingzy.ledger.ui.feature.analytics.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardIconButton
import cn.turingzy.ledger.ui.component.picker.CalendarSelection
import cn.turingzy.ledger.ui.feature.analytics.AnalyticsUiState
import cn.turingzy.ledger.ui.feature.analytics.calculation.TopTransactionGroup
import cn.turingzy.ledger.ui.feature.analytics.calculation.groupTopAnalyticsTransactions
import cn.turingzy.ledger.ui.feature.analytics.sheet.AnalyticsTransactionSheet
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberUiAction
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 当前周期的收支榜，可对榜内账单按分类聚合，固定表头下方最多显示五行。 */
@Composable
internal fun AnalyticsTopTransactionsCard(
    state: AnalyticsUiState.Success,
    onTransactionClick: (Long) -> Unit,
) {
    var income by rememberSaveable { mutableStateOf(false) }
    var groupByCategory by rememberSaveable { mutableStateOf(false) }
    val transactions = if (income) state.topIncome else state.topExpenses
    val rows = remember(transactions, groupByCategory) {
        if (groupByCategory) groupTopAnalyticsTransactions(transactions)
        else transactions.map { TopTransactionGroup(listOf(it)) }
    }
    var selectedGroup by remember(income, groupByCategory, state.timeScope, state.periodStart, state.periodEnd) {
        mutableStateOf<TopTransactionGroup?>(null)
    }
    val colors = LedgerStyle.colors
    val typography = LedgerStyle.typography
    val spacing = LedgerStyle.spacing
    val dimensions = LedgerStyle.dimensions
    val rowHeight = with(LocalDensity.current) { typography.bodySmall.lineHeight.toDp() } + spacing.extraSmall * 2
    val rankColumn = Modifier.width(dimensions.compactIconButton)
    val rowPadding = Modifier.padding(horizontal = spacing.large)
    val headerStyle = typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    val dividerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = AnalyticsGridLineAlpha)
    val cardShape = LedgerStyle.shapes.summaryCard

    DashboardCard(
        title = stringResource(R.string.ui_top_transactions),
        headerActions = { AnalyticsIncomeExpenseSelector(income) { income = it } },
        shape = cardShape,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(cardShape).background(LedgerStyle.colors.chart.infoBackground),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = dimensions.listIconContainer).then(rowPadding),
                horizontalArrangement = Arrangement.spacedBy(spacing.inlineGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ui_transaction_rank), rankColumn,
                    color = colors.textSecondary, style = headerStyle, textAlign = TextAlign.Center,
                )
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_category), color = colors.textSecondary, style = headerStyle)
                    SummaryCardIconButton(
                        imageVector = MaterialSymbols.Merge,
                        contentDescription = stringResource(R.string.ui_group_top_transactions),
                        onClick = rememberUiAction({ groupByCategory = !groupByCategory }, UiInteractionKind.Selection),
                        // 20dp 图标在 24dp 圆形按压区域内居中，左边保留 2dp。
                        modifier = Modifier.size(LedgerStyle.icons.default)
                            .semantics { selected = groupByCategory },
                        containerColor = Color.Transparent,
                        contentColor = if (groupByCategory) colors.info else colors.textSecondary,
                        iconSize = LedgerStyle.icons.inline,
                    )
                }
                Text(
                    stringResource(if (income) R.string.ui_income else R.string.ui_expense),
                    color = colors.textSecondary, style = headerStyle,
                )
            }
            HorizontalDivider(thickness = spacing.hairline, color = dividerColor.copy(alpha = 0.5f))
            if (rows.isEmpty()) {
                Text(
                    stringResource(if (income) R.string.ui_no_income else R.string.ui_no_expenses),
                    Modifier.fillMaxWidth().padding(spacing.large),
                    color = colors.textSecondary, style = typography.bodySmall, textAlign = TextAlign.Center,
                )
            } else {
                key(income, groupByCategory, state.timeScope, state.periodStart, state.periodEnd) {
                    Column(Modifier.fillMaxWidth().heightIn(max = rowHeight * 5).verticalScroll(rememberScrollState())) {
                        rows.forEachIndexed { index, group ->
                            key(if (groupByCategory) group.categoryId else group.first.id) {
                                Box {
                                    TopTransactionRow(
                                        rank = index + 1,
                                        group = group,
                                        height = rowHeight,
                                        onClick = {
                                            if (groupByCategory) selectedGroup = group
                                            else onTransactionClick(group.first.id)
                                        },
                                    )
                                    if (index > 0) {
                                        HorizontalDivider(
                                            thickness = AnalyticsGridLineThickness,
                                            color = dividerColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    selectedGroup?.let { selection ->
        rows.firstOrNull { it.categoryId == selection.categoryId }?.let { group ->
            AnalyticsTransactionSheet(
                title = group.first.category?.category?.name ?: stringResource(R.string.business_uncategorized),
                subtitle = CalendarSelection(state.periodStart, state.periodEnd).displayRange(),
                transactions = group.transactions,
                onDismiss = { selectedGroup = null },
                groupByDate = false,
                summaryType = group.first.type,
            )
        }
    }
}

/** 用一行展示排名、分类和主币种金额，整行可打开对应的账单。 */
@Composable
private fun TopTransactionRow(rank: Int, group: TopTransactionGroup, height: Dp, onClick: () -> Unit) {
    val colors = LedgerStyle.colors
    val typography = LedgerStyle.typography
    val spacing = LedgerStyle.spacing
    val dimensions = LedgerStyle.dimensions
    val highlighted = rank <= 3
    Row(
        Modifier.fillMaxWidth().height(height).uiClickable(onClick = onClick)
            .padding(horizontal = spacing.large, vertical = spacing.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(spacing.inlineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(dimensions.compactIconButton), contentAlignment = Alignment.Center) {
            Box(
                if (highlighted) {
                    Modifier.sizeIn(minWidth = spacing.extraLarge, minHeight = spacing.extraLarge)
                        .background(colors.info.copy(alpha = 0.12f), LedgerStyle.shapes.pill)
                } else {
                    Modifier
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    rank.toString(),
                    color = if (highlighted) colors.info else colors.textSecondary,
                    style = typography.caption,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        Text(
            group.first.category?.category?.name ?: stringResource(R.string.business_uncategorized),
            Modifier.weight(1f),
            style = typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AnalyticsAmountText(
            group.totalAmount,
            textAlign = TextAlign.End,
            fontSize = typography.bodyMedium.fontSize,
            useGrouping = true,
            contentColor = colors.transaction(group.first.type),
        )
    }
}
