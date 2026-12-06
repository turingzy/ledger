package cn.turingzy.ledger.ui.feature.wallet.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.IconButtonContentBase
import cn.turingzy.ledger.ui.component.card.bank.BankCardAspectRatio
import cn.turingzy.ledger.ui.component.card.bank.TitaniumBankCard
import cn.turingzy.ledger.ui.component.input.CompactSwitch
import cn.turingzy.ledger.ui.component.input.FormInputBase
import cn.turingzy.ledger.ui.component.picker.PeriodPickerPillHeight
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountFormInput
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountCardNumberMaxLength
import cn.turingzy.ledger.ui.feature.wallet.sheet.limitAccountName
import cn.turingzy.ledger.ui.interaction.rememberPressFeedbackProgress
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 账户资料行中可编辑、可承载保存按钮的字段。 */
internal enum class AccountDetailField { CardFace, Name, CardNumber }

/** 周期选择上方的一行账户资料，宽度随内容变化，超出时可横向滚动。 */
@Composable
internal fun AccountDetailsRow(
    input: AccountFormInput,
    template: CardTemplate?,
    editable: Boolean,
    nameError: Boolean,
    cardNumberError: Boolean,
    includedInTotal: Boolean,
    saveAfter: AccountDetailField?,
    saveEnabled: Boolean,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onCardNumberChange: (String) -> Unit,
    onChooseCardFace: () -> Unit,
    onIncludedInTotalChange: (Boolean) -> Unit,
) {
    val nameLabel = stringResource(R.string.ui_account_name)
    val faceLabel = stringResource(R.string.ui_card_design)
    val includeLabel = stringResource(R.string.ui_include_in_total_assets)
    val style = LedgerStyle.typography.periodPill.copy(color = LedgerStyle.colors.textPrimary)
    val focusManager = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitaniumBankCard(
            template = template,
            modifier = Modifier.width(PeriodPickerPillHeight * BankCardAspectRatio).height(PeriodPickerPillHeight)
                .clip(LedgerStyle.shapes.control)
                .uiClickable(enabled = editable, onClick = onChooseCardFace)
                .semantics { contentDescription = faceLabel },
            thumbnail = true,
        )
        if (saveAfter == AccountDetailField.CardFace) AccountDetailsSaveCheck(saveEnabled, onSave)
        FormInputBase(
            value = input.name,
            onValueChange = { onNameChange(it.limitAccountName()) },
            textStyle = style,
            modifier = Modifier.detailsPill(input.name, style)
                .semantics { contentDescription = nameLabel },
            enabled = editable,
            isError = nameError,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            decorationBox = { field ->
                Box(
                    Modifier.fillMaxHeight().padding(horizontal = LedgerStyle.spacing.large),
                    contentAlignment = Alignment.CenterStart,
                ) { field() }
            },
        )
        if (saveAfter == AccountDetailField.Name) AccountDetailsSaveCheck(saveEnabled, onSave)
        AccountDetailCardNumber(
            value = input.cardNumber,
            editable = editable && input.isBankCard,
            isError = cardNumberError,
            onChange = onCardNumberChange,
        )
        if (saveAfter == AccountDetailField.CardNumber) AccountDetailsSaveCheck(saveEnabled, onSave)
        CompactSwitch(
            includedInTotal, onIncludedInTotalChange,
            Modifier.height(PeriodPickerPillHeight).semantics { contentDescription = includeLabel },
        )
    }
}

/** 保存勾独立于字段背景，其高度沿用资料行的控件尺寸。 */
@Composable
private fun AccountDetailsSaveCheck(enabled: Boolean, onSave: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val progress = rememberPressFeedbackProgress(source, enabled)
    val tint = MaterialTheme.colorScheme.tertiary
    val pressedColor = LedgerStyle.colors.textPrimary
    IconButtonContentBase(
        onClick = onSave,
        modifier = Modifier.size(PeriodPickerPillHeight),
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = tint,
            disabledContentColor = tint.copy(alpha = LedgerStyle.opacity.disabled),
        ),
        interactionSource = source,
        showPressFeedback = false,
    ) {
        Icon(
            MaterialSymbols.Check,
            stringResource(R.string.ui_save_account),
            Modifier.size(LedgerStyle.icons.default).drawBehind {
                if (progress.value > 0f) {
                    drawCircle(pressedColor.copy(alpha = LedgerStyle.opacity.pressed * progress.value))
                }
            },
        )
    }
}

/** 显示已保存的完整卡号，点按后在原位编辑。 */
@Composable
private fun AccountDetailCardNumber(
    value: String,
    editable: Boolean,
    isError: Boolean,
    onChange: (String) -> Unit,
) {
    val label = stringResource(R.string.wallet_card_number)
    val style = LedgerStyle.typography.periodPill.copy(
        color = if (isError) LedgerStyle.colors.destructive else LedgerStyle.colors.textPrimary,
        fontFamily = FontFamily.Monospace,
    )
    val focusManager = LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    val editingNumber = editing && editable
    val display = if (editingNumber) value else value.ifBlank { "—" }
    Box(
        Modifier.detailsPill(display, style)
            .then(if (editingNumber) Modifier else Modifier.uiClickable(enabled = editable) { editing = true })
            .padding(horizontal = LedgerStyle.spacing.large),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (editingNumber) {
            val requester = remember { FocusRequester() }
            var hadFocus by remember { mutableStateOf(false) }
            FormInputBase(
                value = value,
                onValueChange = { onChange(it.filter { digit -> digit in '0'..'9' }.take(AccountCardNumberMaxLength)) },
                textStyle = style,
                modifier = Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged { state ->
                    if (state.isFocused) hadFocus = true
                    else if (hadFocus) editing = false
                }.semantics { contentDescription = label },
                isError = isError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
            LaunchedEffect(requester) { requester.requestFocus() }
        } else {
            BasicText(
                text = display,
                modifier = Modifier.semantics { contentDescription = label },
                style = style,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** 胶囊按文字测量宽度，保留输入光标和日期控件同款内边距。 */
@Composable
private fun Modifier.detailsPill(value: String, style: TextStyle): Modifier {
    val measured = rememberTextMeasurer().measure(value.ifEmpty { "—" }, style, softWrap = false, maxLines = 1)
    val spacing = LedgerStyle.spacing
    val textWidth = with(LocalDensity.current) { measured.size.width.toDp() }
    return width(textWidth + spacing.large * 2f + spacing.hairline).height(PeriodPickerPillHeight)
        .clip(LedgerStyle.shapes.pill).background(LedgerStyle.colors.surface)
}
