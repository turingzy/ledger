package cn.turingzy.ledger.ui.feature.wallet.component

import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.isBankCard
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.ActionButtonBase
import cn.turingzy.ledger.ui.component.base.LoadingSpinnerBase
import cn.turingzy.ledger.ui.component.biz.AmountSizeBiz
import cn.turingzy.ledger.ui.component.biz.AmountTextBiz
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardVisibilityButton
import cn.turingzy.ledger.ui.feature.wallet.WalletSectionLabel
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberPressFeedbackProgress
import cn.turingzy.ledger.ui.theme.LedgerStyle
import kotlinx.coroutines.delay

/** 在卡组正下方显示当前账户的原币余额、转账入口及已保存的银行卡号。 */
@Composable
internal fun WalletAccountBalance(
    account: Account,
    onTransfer: () -> Unit,
) {
    val spacing = LedgerStyle.spacing
    Column(
        Modifier.fillMaxWidth().padding(horizontal = spacing.extraSmall),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.labelGap)) {
            WalletSectionLabel(stringResource(R.string.wallet_account_balance))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sectionGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AmountTextBiz(
                    account.currentBalance, account.currency,
                    modifier = Modifier.weight(1f),
                    useGrouping = true, size = AmountSizeBiz.Hero, showCurrencyCode = true,
                )
                WalletAccountAction(onClick = onTransfer, interaction = UiInteractionKind.Navigation) {
                    Text(stringResource(R.string.ui_transfer), style = LedgerStyle.typography.button)
                }
            }
        }
        if (account.type.isBankCard) {
            val cardNumber = account.cardDetails?.number ?: account.cardNumber?.takeLast(4)
            val digits = remember(cardNumber) { cardNumber.orEmpty().filter { it in '0'..'9' } }
            if (digits.isNotEmpty()) WalletBankCardNumber(account.id, digits)
        }
    }
}

/** 默认遮住前缀，末四位始终显示在同一组。 */
@Composable
private fun WalletBankCardNumber(accountId: Long, digits: String) {
    var hidden by remember(accountId, digits) { mutableStateOf(true) }
    val hasFullNumber = digits.length > 4
    val display = remember(digits, hidden) {
        val number = if (hidden) "•".repeat((digits.length - 4).coerceAtLeast(0)) + digits.takeLast(4) else digits
        number.reversed().chunked(4).asReversed().joinToString(" ") { it.reversed() }
    }
    val spacing = LedgerStyle.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.labelGap)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WalletSectionLabel(stringResource(R.string.wallet_card_number))
            if (hasFullNumber) {
                SummaryCardVisibilityButton(
                    hidden = hidden,
                    contentDescription = stringResource(
                        if (hidden) R.string.wallet_show_card_number else R.string.wallet_hide_card_number,
                    ),
                    onClick = { hidden = !hidden },
                    contentColor = LedgerStyle.colors.textSecondary,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                display,
                Modifier.weight(1f),
                style = LedgerStyle.typography.cardNumber.copy(
                    letterSpacing = .5.sp,
                    textDirection = TextDirection.Ltr,
                ),
                color = LedgerStyle.colors.textPrimary,
            )
            if (hasFullNumber) WalletCardCopyButton(accountId, digits)
        }
    }
}

/** 将原始数字复制到剪贴板，旋转反馈结束后以绿色勾确认三秒。 */
@Composable
private fun WalletCardCopyButton(accountId: Long, digits: String) {
    val context = LocalContext.current
    val colors = LedgerStyle.colors
    var feedback by remember(accountId, digits) { mutableStateOf(CopyFeedback.Ready) }
    LaunchedEffect(accountId, digits, feedback) {
        when (feedback) {
            CopyFeedback.Ready -> Unit
            CopyFeedback.Spinning -> {
                delay(350)
                feedback = CopyFeedback.Copied
            }
            CopyFeedback.Copied -> {
                delay(3_000)
                feedback = CopyFeedback.Ready
            }
        }
    }
    val description = stringResource(
        if (feedback == CopyFeedback.Copied) R.string.wallet_card_number_copied else R.string.wallet_copy_card_number,
    )
    WalletAccountAction(
        modifier = Modifier.semantics {
            contentDescription = description
            liveRegion = LiveRegionMode.Polite
        },
        onClick = {
            if (feedback == CopyFeedback.Ready) {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                if (clipboard != null) {
                    val clip = ClipData.newPlainText(description, digits)
                    clip.description.extras = PersistableBundle().apply {
                        // Android 13+ reads this key to hide sensitive text in its clipboard preview.
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                    clipboard.setPrimaryClip(clip)
                    feedback = CopyFeedback.Spinning
                }
            }
        },
    ) {
        Box(Modifier.widthIn(min = LedgerStyle.icons.default), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.wallet_copy),
                Modifier.alpha(if (feedback == CopyFeedback.Ready) 1f else 0f).clearAndSetSemantics {},
                style = LedgerStyle.typography.button,
            )
            when (feedback) {
                CopyFeedback.Ready -> Unit
                CopyFeedback.Spinning -> LoadingSpinnerBase(Modifier.clearAndSetSemantics {})
                CopyFeedback.Copied -> Icon(
                    MaterialSymbols.Check, contentDescription = null,
                    Modifier.size(LedgerStyle.icons.default), tint = colors.success,
                )
            }
        }
    }
}

private enum class CopyFeedback { Ready, Spinning, Copied }

/** 余额与卡号操作共用胶囊尺寸和按压动画。 */
@Composable
private fun WalletAccountAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interaction: UiInteractionKind = UiInteractionKind.Action,
    content: @Composable () -> Unit,
) {
    val spacing = LedgerStyle.spacing
    val colors = LedgerStyle.colors
    val buttonHeight = with(LocalDensity.current) {
        LedgerStyle.typography.heroAmount.lineHeight.toDp() - spacing.extraSmall
    }
    val source = remember { MutableInteractionSource() }
    val progress = rememberPressFeedbackProgress(source)
    ActionButtonBase(
        onClick = onClick,
        modifier = modifier.height(buttonHeight).graphicsLayer {
            val scale = 1f - progress.value * .05f
            scaleX = scale
            scaleY = scale
        },
        shape = LedgerStyle.shapes.pill,
        colors = ButtonDefaults.buttonColors(containerColor = colors.surface, contentColor = colors.textPrimary),
        elevation = null,
        contentPadding = PaddingValues(horizontal = spacing.extraLarge),
        interactionSource = source,
        interaction = interaction,
        showPressFeedback = false,
    ) { content() }
}
