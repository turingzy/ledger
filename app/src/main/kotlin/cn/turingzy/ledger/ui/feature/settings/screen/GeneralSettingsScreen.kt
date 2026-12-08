package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.GeneralOptions
import cn.turingzy.ledger.model.settings.WalletAccountPreferences
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.AppStateViewModel
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.SectionHeaderBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderVariantBase
import cn.turingzy.ledger.ui.component.base.StatusMessageBase
import cn.turingzy.ledger.ui.component.base.ListRowBase
import cn.turingzy.ledger.ui.component.base.ListRowDividerBase
import cn.turingzy.ledger.ui.component.input.CompactSwitch
import cn.turingzy.ledger.ui.component.input.GeneralPreferencesForm
import cn.turingzy.ledger.ui.component.input.LockedReportingCurrency
import cn.turingzy.ledger.ui.component.input.PreferenceChoice
import cn.turingzy.ledger.ui.feature.settings.SettingsGroup
import cn.turingzy.ledger.ui.feature.settings.WalletSettingsViewModel
import cn.turingzy.ledger.ui.feature.settings.component.SettingsInfoButton
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 展示常规设置并即时保存各项偏好。 */
@Composable
internal fun GeneralSettingsScreen(
    onBack: () -> Unit,
    viewModel: AppStateViewModel,
    accounts: List<AccountWithTemplate>,
    walletSettingsViewModel: WalletSettingsViewModel,
) {
    val settings by viewModel.preferences.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val saveFailed by walletSettingsViewModel.saveFailed.collectAsStateWithLifecycle()
    val draft = settings ?: return
    GeneralSettingsContent(
        draft = draft, busy = busy, message = message, onBack = onBack,
        onPreferencesChange = { if (it != draft) viewModel.save(it) },
        onOptionsChange = viewModel::updateGeneralOptions,
        accounts = accounts,
        onExpenseChange = walletSettingsViewModel::setExpenseAccount,
        onIncomeChange = walletSettingsViewModel::setIncomeAccount,
    )
    if (saveFailed) {
        BaseAlertDialog(
            onDismissRequest = walletSettingsViewModel::dismissError,
            text = { Text(stringResource(R.string.wallet_settings_save_failed)) },
            onConfirm = walletSettingsViewModel::dismissError,
            showCancel = false,
            confirmLabel = stringResource(R.string.ui_ok),
        )
    }
}

/** 展示外观、个性化和优先账户设置。 */
@Composable
internal fun GeneralSettingsContent(
    draft: AppPreferences,
    busy: Boolean,
    message: String?,
    onPreferencesChange: (AppPreferences) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOptionsChange: ((GeneralOptions) -> GeneralOptions) -> Unit,
    accounts: List<AccountWithTemplate> = emptyList(),
    onExpenseChange: (Long?) -> Unit = {},
    onIncomeChange: (Long?) -> Unit = {},
) {
    SettingsSubpageScaffold(title = stringResource(R.string.general_settings), onBack = onBack, modifier = modifier) {
        val options = draft.generalOptions ?: GeneralOptions()
        Column(
            Modifier.fillMaxSize().settingsPageScroll(),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        ) {
            SectionHeaderBase(
                stringResource(R.string.general_appearance),
                variant = SectionHeaderVariantBase.Supporting,
            )
            GeneralPreferencesForm(draft, onPreferencesChange, enabled = !busy) {
                CashflowColorsPreference(options.swapIncomeExpenseColors) { swapped ->
                    onOptionsChange { it.copy(swapIncomeExpenseColors = swapped) }
                }
            }
            SectionHeaderBase(
                stringResource(R.string.general_personalization),
                variant = SectionHeaderVariantBase.Supporting,
            )
            PersonalizationPreferences(draft.primaryCurrency, options, onOptionsChange)
            PreferredAccountPreferences(
                accounts = accounts,
                preferences = draft.walletAccounts ?: WalletAccountPreferences(),
                onExpenseChange = onExpenseChange,
                onIncomeChange = onIncomeChange,
            )
            message?.let { StatusMessageBase(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** 下拉项和收起后的值都显示各方案实际使用的颜色。 */
@Composable
private fun CashflowColorsPreference(swapped: Boolean, onChange: (Boolean) -> Unit) {
    val red = MaterialTheme.colorScheme.error
    val green = MaterialTheme.colorScheme.tertiary
    val defaultText = cashflowColorText(
        stringResource(R.string.general_red_expense), red,
        stringResource(R.string.general_green_income), green,
    )
    val swappedText = cashflowColorText(
        stringResource(R.string.general_green_expense), green,
        stringResource(R.string.general_red_income), red,
    )
    val selectedText = if (swapped) {
        cashflowColorText(
            stringResource(R.string.general_green_expense_short), green,
            stringResource(R.string.general_red_income_short), red,
        )
    } else {
        cashflowColorText(
            stringResource(R.string.general_red_expense_short), red,
            stringResource(R.string.general_green_income_short), green,
        )
    }
    PreferenceChoice(
        title = stringResource(R.string.general_cashflow_colors),
        selected = swapped.toString(),
        options = listOf("false" to defaultText.text, "true" to swappedText.text),
        selectedText = selectedText,
        optionText = { if (it.first == "true") swappedText else defaultText },
        menuWidth = 240.dp,
        horizontalPadding = LedgerStyle.spacing.rowHorizontal,
        onSelect = { onChange(it.toBoolean()) },
    )
}

/** 分别为支出和收入文案着色，分隔符沿用所在行的文字颜色。 */
private fun cashflowColorText(expense: String, expenseColor: Color, income: String, incomeColor: Color): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(color = expenseColor)) { append(expense) }
        append(" / ")
        withStyle(SpanStyle(color = incomeColor)) { append(income) }
    }

/** 优先账户下拉菜单沿用账户列表顺序，只显示有效账户。 */
@Composable
private fun PreferredAccountPreferences(
    accounts: List<AccountWithTemplate>,
    preferences: WalletAccountPreferences,
    onExpenseChange: (Long?) -> Unit,
    onIncomeChange: (Long?) -> Unit,
) {
    val valid = remember(accounts) { accounts.filterNot { it.account.isDeleted } }
    val accountNames = valid.associate { it.account.id to it.account.name }
    val options = listOf("" to stringResource(R.string.wallet_settings_no_preferred_account)) +
        accountNames.map { (id, name) -> id.toString() to name }
    SectionHeaderBase(
        stringResource(R.string.wallet_settings_preferred_accounts),
        variant = SectionHeaderVariantBase.Supporting,
    )
    SettingsGroup {
        PreferenceChoice(
            title = stringResource(R.string.wallet_settings_preferred_expense),
            selected = preferences.preferredAccount(TransactionType.EXPENSE, valid)?.toString().orEmpty(),
            options = options,
            enabled = valid.isNotEmpty(),
            horizontalPadding = LedgerStyle.spacing.rowHorizontal,
            onSelect = { onExpenseChange(it.toLongOrNull()) },
        )
        ListRowDividerBase(startInset = LedgerStyle.spacing.rowHorizontal)
        PreferenceChoice(
            title = stringResource(R.string.wallet_settings_preferred_income),
            selected = preferences.preferredAccount(TransactionType.INCOME, valid)?.toString().orEmpty(),
            options = options,
            enabled = valid.isNotEmpty(),
            horizontalPadding = LedgerStyle.spacing.rowHorizontal,
            onSelect = { onIncomeChange(it.toLongOrNull()) },
        )
    }
}

/** 个性化分组展示汇总币种以及交互、记账开关。 */
@Composable
private fun PersonalizationPreferences(
    primaryCurrency: String,
    options: GeneralOptions,
    update: ((GeneralOptions) -> GeneralOptions) -> Unit,
) {
    SettingsGroup {
        LockedReportingCurrency(primaryCurrency)
        ListRowDividerBase()
        GeneralSwitchRow(stringResource(R.string.general_haptic_feedback), options.hapticFeedback) { enabled ->
            update { it.copy(hapticFeedback = enabled) }
        }
        ListRowDividerBase()
        GeneralSwitchRow(
            title = stringResource(R.string.general_copy_with_current_time),
            checked = options.copyWithCurrentTime,
            titleAccessory = {
                SettingsInfoButton(
                    title = stringResource(R.string.general_copy_time_info_title),
                    message = stringResource(R.string.general_copy_time_info_body),
                )
            },
        ) { enabled ->
            update { it.copy(copyWithCurrentTime = enabled) }
        }
    }
}

/** 为开关提供与左侧标题对应的无障碍名称。 */
@Composable
private fun GeneralSwitchRow(
    title: String,
    checked: Boolean,
    titleAccessory: (@Composable () -> Unit)? = null,
    onChange: (Boolean) -> Unit,
) {
    ListRowBase(
        headline = {
            if (titleAccessory == null) Text(title, style = MaterialTheme.typography.bodyLarge)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge)
                titleAccessory()
            }
        },
        contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.rowHorizontal),
        trailing = {
            CompactSwitch(checked, onChange, Modifier.semantics { contentDescription = title })
        },
    )
}
