package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.reportingCurrencyCodes
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.ActionButtonBase
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.PageFrameBase
import cn.turingzy.ledger.ui.component.base.StatusMessageBase
import cn.turingzy.ledger.ui.component.biz.currencyOptionsBiz
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardIconButton
import cn.turingzy.ledger.ui.component.input.GeneralPreferencesForm
import cn.turingzy.ledger.ui.component.input.PreferenceChoice
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.theme.LedgerTheme

/** 首次进入账本前确认语言、主题和汇总币种。 */
@Composable
internal fun LedgerSetupScreen(
    draft: AppPreferences,
    busy: Boolean,
    message: String?,
    onPreferencesChange: (AppPreferences) -> Unit,
    onConfirm: (AppPreferences) -> Unit,
) {
    val suggestedCurrency = draft.reportingCurrencySuggestion
    var chosenCurrency by rememberSaveable { mutableStateOf<String?>(null) }
    var showCurrencyInfo by rememberSaveable { mutableStateOf(false) }
    val selectedCurrency = chosenCurrency ?: suggestedCurrency
    val currencies = remember { reportingCurrencyCodes.sorted() }
    PageFrameBase {
        Column(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 420.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(LedgerStyle.spacing.large),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.block),
        ) {
            Text(stringResource(R.string.initial_setup_title), style = MaterialTheme.typography.headlineSmall)
            GeneralPreferencesForm(draft, onPreferencesChange, enabled = !busy) {
                PreferenceChoice(
                    title = stringResource(R.string.display_currency),
                    selected = selectedCurrency.orEmpty(),
                    options = currencyOptionsBiz(currencies),
                    enabled = !busy,
                    selectedLabel = selectedCurrency ?: stringResource(R.string.reporting_currency_select),
                    menuWidth = LedgerStyle.dimensions.currencyDropdownWidth,
                    horizontalPadding = LedgerStyle.spacing.rowHorizontal,
                    centerSelectedOptionOnOpen = true,
                    searchPlaceholder = stringResource(R.string.ui_search_currencies),
                    titleAccessory = {
                        SummaryCardIconButton(
                            imageVector = MaterialSymbols.Info,
                            contentDescription = stringResource(R.string.reporting_currency_info_title),
                            onClick = { showCurrencyInfo = true },
                            modifier = Modifier.size(LedgerStyle.icons.default),
                            enabled = !busy,
                            containerColor = Color.Transparent,
                            contentColor = LedgerStyle.colors.textSecondary,
                            iconSize = LedgerStyle.icons.small,
                        )
                    },
                    onSelect = { chosenCurrency = it },
                )
            }
            Text(
                stringResource(R.string.reporting_currency_setup_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            message?.let { StatusMessageBase(it, color = MaterialTheme.colorScheme.error) }
            ActionButtonBase(
                onClick = { selectedCurrency?.let { onConfirm(draft.copy(primaryCurrency = it)) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedCurrency != null && !busy,
            ) {
                Text(stringResource(R.string.ui_confirm))
            }
        }
    }
    if (showCurrencyInfo) BaseAlertDialog(
        onDismissRequest = { showCurrencyInfo = false },
        onConfirm = { showCurrencyInfo = false },
        confirmLabel = stringResource(R.string.ui_ok),
        showCancel = false,
        title = { Text(stringResource(R.string.reporting_currency_info_title)) },
        text = { Text(stringResource(R.string.reporting_currency_info_body)) },
    )
}

@Preview(showBackground = true)
@Composable
private fun LedgerSetupPreview() {
    LedgerTheme {
        LedgerSetupScreen(
            AppPreferences(reportingCurrencySuggestion = "CNY"), busy = false, message = null,
            onPreferencesChange = {}, onConfirm = {},
        )
    }
}
