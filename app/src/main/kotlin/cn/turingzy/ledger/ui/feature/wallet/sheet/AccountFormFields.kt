package cn.turingzy.ledger.ui.feature.wallet.sheet

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.FormFieldFrameBase
import cn.turingzy.ledger.ui.component.card.bank.titaniumTitle
import cn.turingzy.ledger.ui.component.input.DropdownDirection
import cn.turingzy.ledger.ui.component.input.FormDropdown
import cn.turingzy.ledger.ui.component.input.FormTextField
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 显示当前卡面名称，点击打开卡面选择器。 */
@Composable
internal fun AccountCardFaceField(
    template: CardTemplate?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FormFieldFrameBase(stringResource(R.string.ui_card_design), modifier = modifier, onClick = onClick) {
        Text(
            template.titaniumTitle(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            MaterialSymbols.ChevronRight, stringResource(R.string.ui_select_card_design),
            Modifier.size(LedgerStyle.icons.inline), tint = LedgerStyle.colors.textSecondary,
        )
    }
}

/** 添加账户和账户详情共享是否计入总资产的表单控件。 */
@Composable
internal fun AccountTotalAssetsField(
    included: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    direction: DropdownDirection = DropdownDirection.DOWN,
    underlined: Boolean = false,
) {
    val yes = stringResource(R.string.ui_yes)
    val no = stringResource(R.string.ui_no)
    FormDropdown(
        label = stringResource(R.string.ui_include_in_total_assets),
        value = if (included) yes else no,
        options = listOf(true, false),
        optionLabel = { if (it) yes else no },
        onSelect = onSelect,
        modifier = modifier,
        isSelected = { it == included },
        direction = direction,
        underlined = underlined,
    )
}

/** 共用有效期的输入样式和 MM/YY 格式。 */
@Composable
internal fun AccountExpiryField(
    value: String,
    onChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
    underlined: Boolean = false,
) {
    FormTextField(
        label = stringResource(R.string.wallet_card_expiry),
        value = value,
        onValueChange = { raw ->
            val digits = raw.filter { it in '0'..'9' }.take(4)
            onChange(if (digits.length > 2) digits.take(2) + "/" + digits.drop(2) else digits)
        },
        modifier = modifier, placeholder = "MM/YY", keyboardType = KeyboardType.Number,
        isError = isError, underlined = underlined,
    )
}
