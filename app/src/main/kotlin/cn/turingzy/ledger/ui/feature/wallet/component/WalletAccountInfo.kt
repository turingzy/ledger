package cn.turingzy.ledger.ui.feature.wallet.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.resolveBuiltInAppearance
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.CardBase
import cn.turingzy.ledger.ui.component.base.DividerBase
import cn.turingzy.ledger.ui.component.biz.AmountSizeBiz
import cn.turingzy.ledger.ui.component.biz.AmountTextBiz
import cn.turingzy.ledger.ui.component.card.bank.BankCardAspectRatio
import cn.turingzy.ledger.ui.component.card.bank.TitaniumBankCard
import cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton
import cn.turingzy.ledger.ui.component.input.DropdownDirection
import cn.turingzy.ledger.ui.component.input.FormInputBase
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountCardFaceDialog
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountFormInput
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountTotalAssetsField
import cn.turingzy.ledger.ui.interaction.rememberUiAction
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 钱包账户卡允许直接编辑资料，并从缩略图切换卡面。 */
@Composable
internal fun WalletAccountInfo(
    entry: AccountWithTemplate,
    templates: List<CardTemplate>,
    onUpdate: (Account) -> Unit,
    onDelete: (Long) -> Unit,
    onCreateCardFace: (suspend (CardTemplate) -> Long?)? = null,
) {
    val account = entry.account
    val details = account.cardDetails
    var input by remember(account.id) {
        mutableStateOf(AccountFormInput(
            name = account.name,
            type = account.type,
            currency = account.currency,
            cardNumber = (details?.number ?: account.cardNumber).orEmpty(),
            templateId = account.templateId,
            includeInTotal = account.includeInTotal,
            cardExpiry = details?.expiry.orEmpty(),
        ))
    }
    var lastSubmittedInput by remember(account.id) { mutableStateOf(input) }
    var confirmDelete by remember(account.id) { mutableStateOf(false) }
    var choosingFace by remember(account.id) { mutableStateOf(false) }
    val spacing = LedgerStyle.spacing
    val colors = LedgerStyle.colors
    val focusManager = LocalFocusManager.current
    val template = templates.firstOrNull { !it.isDeleted && it.id == input.templateId }
        ?: entry.template?.takeIf { it.id == input.templateId }

    fun update(next: AccountFormInput) {
        if (next == input) return
        input = next
        // 各行独立保存，其他字段输入到一半时仍可修改计入总资产选项。
        val valid = next.copy(
            name = next.name.takeUnless { it.isBlank() } ?: lastSubmittedInput.name,
            cardNumber = if (next.cardNumberValidForDetails(account)) next.cardNumber else lastSubmittedInput.cardNumber,
            cardExpiry = if (next.expiryValid) next.cardExpiry else lastSubmittedInput.cardExpiry,
        )
        if (valid == lastSubmittedInput) return
        valid.toUpdatedAccountOrNull(account, templates)?.let {
            lastSubmittedInput = valid
            onUpdate(it)
        }
    }

    CardBase(
        outlined = true,
        contentPadding = PaddingValues(horizontal = spacing.cardPadding, vertical = spacing.large),
        contentSpacing = spacing.extraSmall,
    ) {
        AccountOverview(
            account = account,
            name = input.name,
            template = template.resolveBuiltInAppearance(templates),
            onNameChange = { update(input.copy(name = it)) },
            onChooseFace = {
                focusManager.clearFocus()
                choosingFace = true
            },
            onDeleteClick = {
                focusManager.clearFocus()
                confirmDelete = true
            },
        )
        Column(
            Modifier.padding(top = spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.tiny),
        ) {
            Text(stringResource(R.string.wallet_account_balance), style = LedgerStyle.typography.cardTitle, color = colors.textSecondary)
            AmountTextBiz(account.currentBalance, account.currency, size = AmountSizeBiz.Hero, useGrouping = true)
        }
        DividerBase()
        if (input.isBankCard) {
            BankCardFields(account, input, onChange = ::update)
        } else {
            AccountTotalAssetsField(
                included = input.includeInTotal, onSelect = { update(input.copy(includeInTotal = it)) },
                direction = DropdownDirection.UP, underlined = true,
            )
        }
    }

    if (choosingFace) {
        AccountCardFaceDialog(
            templates = templates,
            selectedId = input.templateId,
            onDismiss = { choosingFace = false },
            onConfirm = {
                update(input.copy(templateId = it))
                choosingFace = false
            },
            onCreate = onCreateCardFace,
        )
    }

    if (confirmDelete) {
        BaseAlertDialog(
            onDismissRequest = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete(account.id)
            },
            title = { Text(stringResource(R.string.ui_delete_account)) },
            text = { Text(stringResource(R.string.wallet_delete_account_confirmation, account.name)) },
            confirmLabel = stringResource(R.string.bill_delete_action),
            destructive = true,
        )
    }
}

/** 等比例卡面与两行账户文字居中对齐，并随系统字号缩放。 */
@Composable
private fun AccountOverview(
    account: Account,
    name: String,
    template: CardTemplate?,
    onNameChange: (String) -> Unit,
    onChooseFace: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val spacing = LedgerStyle.spacing
    val colors = LedgerStyle.colors
    val typography = LedgerStyle.typography
    val focusManager = LocalFocusManager.current
    val nameLabel = stringResource(R.string.ui_account_name)
    val faceLabel = stringResource(R.string.ui_card_design)
    val nameHeight = with(LocalDensity.current) { typography.sectionTitle.lineHeight.toDp() }
    val metadataHeight = with(LocalDensity.current) { typography.bodySmall.lineHeight.toDp() }
    val thumbnailHeight = (nameHeight + spacing.tiny + metadataHeight) * .9f
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitaniumBankCard(
            template,
            Modifier.width(thumbnailHeight * BankCardAspectRatio).height(thumbnailHeight)
                .clip(LedgerStyle.shapes.control)
                .uiClickable(onClick = onChooseFace)
                .semantics { contentDescription = faceLabel },
            thumbnail = true,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.tiny),
        ) {
            FormInputBase(
                value = name,
                onValueChange = onNameChange,
                textStyle = typography.sectionTitle,
                modifier = Modifier.fillMaxWidth()
                    .semantics { contentDescription = nameLabel },
                isError = name.isBlank(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                decorationBox = { inner ->
                    Box(Modifier.height(nameHeight), contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) Text(nameLabel, style = typography.sectionTitle, color = colors.textSupporting)
                        inner()
                    }
                },
            )
            Box(Modifier.height(metadataHeight), contentAlignment = Alignment.CenterStart) {
                Text(
                    "${account.type.displayName(LocalResources.current)} · ${account.currency}",
                    style = typography.bodySmall, color = colors.textSecondary, maxLines = 1,
                )
            }
        }
        TopBarIconButton(
            imageVector = MaterialSymbols.Delete,
            contentDescription = stringResource(R.string.ui_delete_account),
            onClick = rememberUiAction(onDeleteClick),
            modifier = Modifier.align(Alignment.Top),
            contentColor = colors.destructive,
        )
    }
}
