package cn.turingzy.ledger.ui.feature.wallet.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.resolveBuiltInAppearance
import cn.turingzy.ledger.ui.component.base.ActionButtonBase
import cn.turingzy.ledger.ui.component.base.BottomSheetHeaderBase
import cn.turingzy.ledger.ui.component.base.primaryActionSheetHeight
import cn.turingzy.ledger.ui.component.biz.LocalCurrencyBiz
import cn.turingzy.ledger.ui.component.biz.currencyOptionsBiz
import cn.turingzy.ledger.ui.component.input.FormDropdown
import cn.turingzy.ledger.ui.component.input.FormTextField
import cn.turingzy.ledger.ui.feature.wallet.component.displayName
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 新增账户表单独立滚动，底部保存按钮避让系统键盘。 */
@Composable
internal fun AddAccountSheetContent(
    onConfirm: (Account) -> Unit,
    modifier: Modifier = Modifier,
    templates: List<CardTemplate> = emptyList(),
    onDismiss: () -> Unit = {},
    saving: Boolean = false,
    saveFailed: Boolean = false,
    onCreateCardFace: (suspend (CardTemplate) -> Long?)? = null,
) {
    val resources = LocalResources.current
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AccountType.DEBIT) }
    var balance by rememberSaveable { mutableStateOf("") }
    var cardNumber by remember { mutableStateOf("") }
    val primaryCurrency = LocalCurrencyBiz.current
    var currency by rememberSaveable { mutableStateOf(primaryCurrency) }
    var templateId by rememberSaveable { mutableStateOf<Long?>(null) }
    var includeInTotal by rememberSaveable { mutableStateOf(true) }
    var showCardFaceDialog by rememberSaveable { mutableStateOf(false) }
    val input = AccountFormInput(name, type, balance, cardNumber, currency, templateId, includeInTotal)
    val result = input.toAccountOrNull(templates)
    val activeTemplates = remember(templates) { templates.filterNot { it.isDeleted } }
    val selectedTemplate = activeTemplates.firstOrNull { it.id == templateId }
    val focusManager = LocalFocusManager.current
    val title = stringResource(R.string.ui_add_account)
    val spacing = LedgerStyle.spacing
    val density = LocalDensity.current
    val bottomInset = maxOf(WindowInsets.ime.getBottom(density), WindowInsets.navigationBars.getBottom(density))
    Column(
        modifier.fillMaxWidth().height(primaryActionSheetHeight())
            .padding(bottom = with(density) { bottomInset.toDp() }),
    ) {
        BottomSheetHeaderBase(
            closeDescription = stringResource(R.string.ui_close_named_sheet, title),
            onClose = {
                focusManager.clearFocus()
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = spacing.large),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.section).padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormTextField(
                label = stringResource(R.string.ui_account_name), value = name, onValueChange = { name = it.limitAccountName() },
                error = stringResource(R.string.wallet_invalid_account_name).takeIf { name.isNotEmpty() && !input.nameValid },
                placeholder = stringResource(R.string.ui_salary_account),
            )
            // 窄屏或放大文字时，下拉字段独占一行。
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = spacing.medium
                val minWidth = with(density) { MaterialTheme.typography.bodyMedium.fontSize.toDp() } * 10.5f
                FlowRow(
                    Modifier.fillMaxWidth(),
                    maxItemsInEachRow = if (maxWidth >= minWidth * 2 + gap) 2 else 1,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    FormDropdown(
                        label = stringResource(R.string.ui_account_type), value = type.displayName(resources),
                        options = AccountType.entries,
                        optionLabel = { it.displayName(resources) }, onSelect = { type = it },
                        modifier = Modifier.weight(1f),
                    )
                    FormDropdown(
                        label = stringResource(R.string.ui_currency), value = currency,
                        options = currencyOptionsBiz(accountCurrencyOptions),
                        optionLabel = { it.second }, isSelected = { it.first == currency },
                        onSelect = { currency = it.first }, modifier = Modifier.weight(1f),
                        menuWidth = LedgerStyle.dimensions.currencyDropdownWidth,
                        searchPlaceholder = stringResource(R.string.ui_search_currencies),
                    )
                    AccountTotalAssetsField(
                        included = includeInTotal, onSelect = { includeInTotal = it }, modifier = Modifier.weight(1f),
                    )
                    AccountCardFaceField(
                        template = selectedTemplate.resolveBuiltInAppearance(activeTemplates),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            focusManager.clearFocus()
                            showCardFaceDialog = true
                        },
                    )
                }
            }
            FormTextField(
                label = stringResource(R.string.ui_opening_balance),
                value = balance, onValueChange = { balance = it.replace('−', '-') }, placeholder = "0.00", suffix = currency,
                error = stringResource(R.string.ui_enter_a_valid_amount).takeIf { input.balanceCents == null && balance != "-" },
                // 信用卡允许输入负号，数字键盘不一定提供该字符。
                keyboardType = if (type == AccountType.CREDIT) KeyboardType.Text else KeyboardType.Decimal,
            )
            if (input.isBankCard) {
                FormTextField(
                    label = stringResource(R.string.wallet_card_number),
                    value = cardNumber,
                    onValueChange = { cardNumber = it.filter { digit -> digit in '0'..'9' }.take(AccountCardNumberMaxLength) },
                    error = stringResource(R.string.wallet_invalid_card_number).takeUnless { input.cardNumberValid },
                    keyboardType = KeyboardType.Number,
                )
            }
        }
        if (saveFailed) Text(
            stringResource(R.string.wallet_account_save_failed),
            Modifier.padding(horizontal = spacing.section),
            color = MaterialTheme.colorScheme.error,
        )
        ActionButtonBase(
            onClick = {
                val account = result ?: return@ActionButtonBase
                focusManager.clearFocus()
                onConfirm(account)
            },
            enabled = result != null && !saving,
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.section)
                .padding(top = spacing.medium, bottom = spacing.large),
        ) {
            Text(stringResource(R.string.ui_save_account))
        }
    }
    if (showCardFaceDialog) {
        AccountCardFaceDialog(
            templates = activeTemplates, selectedId = templateId,
            onDismiss = { showCardFaceDialog = false },
            onCreate = onCreateCardFace,
            onConfirm = {
                templateId = it
                showCardFaceDialog = false
            },
        )
    }
}
