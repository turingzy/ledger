package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.settings.WalletAccountPreferences
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.ListRowBase
import cn.turingzy.ledger.ui.component.base.ListRowDividerBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderVariantBase
import cn.turingzy.ledger.ui.component.biz.LocalWalletAccountPreferences
import cn.turingzy.ledger.ui.component.input.PreferenceChoice
import cn.turingzy.ledger.ui.feature.settings.SettingsGroup
import cn.turingzy.ledger.ui.feature.settings.WalletSettingsViewModel
import cn.turingzy.ledger.ui.feature.settings.component.SettingsReorderGroup
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.theme.LedgerTheme

/** 钱包设置读取当前账户，并即时保存排列顺序和收支优先账户。 */
@Composable
internal fun WalletSettingsScreen(
    accounts: List<AccountWithTemplate>?,
    onBack: () -> Unit,
    viewModel: WalletSettingsViewModel,
) {
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    WalletSettingsContent(
        accounts = accounts,
        preferences = LocalWalletAccountPreferences.current,
        onBack = onBack,
        onReorder = viewModel::reorder,
        onExpenseChange = viewModel::setExpenseAccount,
        onIncomeChange = viewModel::setIncomeAccount,
        saveFailed = saveFailed,
    )
    if (saveFailed) {
        BaseAlertDialog(
            onDismissRequest = viewModel::dismissError,
            text = { Text(stringResource(R.string.wallet_settings_save_failed)) },
            onConfirm = viewModel::dismissError,
            showCancel = false,
            confirmLabel = stringResource(R.string.ui_ok),
        )
    }
}

/** 优先账户下拉菜单和排序行使用同一份有效账户列表。 */
@Composable
private fun WalletSettingsContent(
    accounts: List<AccountWithTemplate>?,
    preferences: WalletAccountPreferences,
    onBack: () -> Unit,
    onReorder: (List<Long>) -> Unit,
    onExpenseChange: (Long?) -> Unit,
    onIncomeChange: (Long?) -> Unit,
    saveFailed: Boolean = false,
) {
    SettingsSubpageScaffold(title = stringResource(R.string.wallet_settings), onBack = onBack) {
        if (accounts == null) return@SettingsSubpageScaffold
        val valid = remember(accounts, preferences.order) {
            preferences.sort(accounts.filterNot { it.account.isDeleted })
        }
        val scrollState = rememberScrollState()
        var viewportTop by remember { mutableFloatStateOf(0f) }
        val accountNames = valid.associate { it.account.id to it.account.name }
        val options = listOf("" to stringResource(R.string.wallet_settings_no_preferred_account)) +
            accountNames.map { (id, name) -> id.toString() to name }
        Column(
            Modifier.fillMaxSize().onGloballyPositioned { viewportTop = it.positionInRoot().y }
                .settingsPageScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        ) {
            SectionHeaderBase(
                stringResource(R.string.wallet_settings_account_order),
                variant = SectionHeaderVariantBase.Supporting,
            )
            if (valid.isEmpty()) {
                SettingsGroup {
                    ListRowBase(headline = { Text(stringResource(R.string.ui_no_accounts)) })
                }
            } else {
                SettingsReorderGroup(
                    items = accountNames.keys.toList(),
                    title = accountNames::getValue,
                    onReorder = onReorder,
                    saveFailed = saveFailed,
                    scrollState = scrollState,
                    viewportTop = viewportTop,
                )
            }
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
    }
}

@Preview(showBackground = true)
@Composable
private fun WalletSettingsPreview() {
    LedgerTheme {
        WalletSettingsContent(
            accounts = listOf(
                AccountWithTemplate(Account(id = 1, name = "Debit card", type = AccountType.DEBIT)),
                AccountWithTemplate(Account(id = 2, name = "Digital wallet", type = AccountType.WALLET)),
            ),
            preferences = WalletAccountPreferences(expenseAccountId = 1),
            onBack = {}, onReorder = {}, onExpenseChange = {}, onIncomeChange = {},
        )
    }
}
