package cn.turingzy.ledger.ui.feature.wallet.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.isBankCard
import cn.turingzy.ledger.model.account.resolveBuiltInAppearance
import cn.turingzy.ledger.ui.component.base.ActionButtonBase
import cn.turingzy.ledger.ui.component.base.CenteredEmptyStateBase
import cn.turingzy.ledger.ui.component.biz.AmountSizeBiz
import cn.turingzy.ledger.ui.component.biz.AmountTextBiz
import cn.turingzy.ledger.ui.component.card.bank.BankCardAspectRatio
import cn.turingzy.ledger.ui.component.card.bank.BankCardMarkInset
import cn.turingzy.ledger.ui.component.card.bank.TitaniumBankCard
import cn.turingzy.ledger.ui.component.card.bank.rememberCircularCardPagerState
import cn.turingzy.ledger.ui.feature.wallet.WalletSectionLabel
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberPressFeedbackProgress
import cn.turingzy.ledger.ui.theme.LedgerStyle
import kotlin.math.abs

private val MaxWalletCardWidth = 312.dp
private const val AdjacentCardScale = .90f

/** 钱包卡片保持统一宽高，多账户时左右露出相邻卡片。 */
@Composable
fun SwipeableBankCardDeck(
    accounts: List<AccountWithTemplate>,
    modifier: Modifier = Modifier,
    selectedAccountId: Long? = null,
    onSelectedAccountChange: (Long) -> Unit = {},
    templates: List<CardTemplate> = emptyList(),
    onOpenAccount: ((Account) -> Unit)? = null,
) {
    val sideInset = LedgerStyle.spacing.extraLarge
    val verticalInset = LedgerStyle.spacing.medium
    val visibleEdge = LedgerStyle.spacing.large
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val deckModifier = Modifier.widthIn(max = MaxWalletCardWidth + sideInset * 2).fillMaxWidth()
        if (accounts.isEmpty()) {
            CenteredEmptyStateBase(
                title = stringResource(R.string.ui_no_accounts),
                modifier = deckModifier.padding(horizontal = sideInset, vertical = verticalInset)
                    .aspectRatio(BankCardAspectRatio),
            )
            return@Box
        }

        val ids = accounts.map { it.account.id }
        val pagerState = rememberCircularCardPagerState(ids, selectedAccountId)
        val onSelectedChange by rememberUpdatedState(onSelectedAccountChange)
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f

        LaunchedEffect(pagerState, ids) {
            snapshotFlow { pagerState.settledPage }.collect { page ->
                onSelectedChange(ids[Math.floorMod(page, ids.size)])
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = deckModifier,
            userScrollEnabled = accounts.size > 1,
            beyondViewportPageCount = 1,
            contentPadding = PaddingValues(horizontal = sideInset, vertical = verticalInset),
        ) { page ->
            WalletAccountCard(
                item = accounts[Math.floorMod(page, accounts.size)],
                templates = templates,
                modifier = Modifier.zIndex(-abs(page - pagerState.currentPage).toFloat()).graphicsLayer {
                    val offset = pagerState.getOffsetDistanceInPages(page)
                    val depth = abs(offset)
                    val scale = lerp(1f, AdjacentCardScale, depth.coerceAtMost(1f))
                    scaleX = scale
                    scaleY = scale
                    alpha = (2f - depth).coerceIn(0f, 1f)

                    // 平移补偿缩放收起的半边宽度，让两侧始终露出相同宽度的卡边。
                    val pageWidth = pagerState.layoutInfo.pageSize.toFloat()
                    val stackSpacing = visibleEdge.toPx() + pageWidth * (1f - AdjacentCardScale) / 2f
                    translationX = offset * (stackSpacing - pageWidth) * direction
                },
                active = page == pagerState.settledPage,
                onOpenAccount = onOpenAccount,
            )
        }
    }
}

/** 仅当前卡面可打开账户流水并向辅助功能提供账户名称。 */
@Composable
private fun WalletAccountCard(
    item: AccountWithTemplate,
    templates: List<CardTemplate>,
    modifier: Modifier,
    active: Boolean,
    onOpenAccount: ((Account) -> Unit)?,
) {
    val openModifier = if (active && onOpenAccount != null) {
        Modifier.clickable(interactionSource = null, indication = null, role = Role.Button) { onOpenAccount(item.account) }
    } else Modifier
    TitaniumBankCard(
        template = item.template.resolveBuiltInAppearance(templates),
        motionEnabled = active,
        modifier = modifier.fillMaxWidth().then(openModifier).then(
            if (active) Modifier.semantics { contentDescription = item.account.name }
            else Modifier.clearAndSetSemantics { hideFromAccessibility() },
        ),
    ) {
        val tail = item.account.cardNumber.orEmpty().filter { it in '0'..'9' }.takeLast(4)
        if (item.account.type.isBankCard && tail.length == 4) {
            WalletCardTail(tail, Modifier.align(Alignment.BottomStart))
        }
    }
}

/** 钱包卡面统一以四个圆点和末四位标识银行卡。 */
@Composable
private fun WalletCardTail(tail: String, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val inset = maxWidth * BankCardMarkInset
        BasicText(
            text = "•••• $tail",
            modifier = Modifier.absolutePadding(left = inset, right = inset, bottom = LedgerStyle.spacing.large),
            style = LedgerStyle.typography.cardNumber.copy(color = Color(0xFFF4F5F7)),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 在卡组正下方显示当前账户的原币余额及转账入口。 */
@Composable
internal fun WalletAccountBalance(account: Account, onTransfer: () -> Unit) {
    val spacing = LedgerStyle.spacing
    val colors = LedgerStyle.colors
    val transferHeight = with(LocalDensity.current) {
        LedgerStyle.typography.heroAmount.lineHeight.toDp() - spacing.extraSmall
    }
    val transferInteractionSource = remember { MutableInteractionSource() }
    val transferPress = rememberPressFeedbackProgress(transferInteractionSource)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = spacing.extraSmall),
        verticalArrangement = Arrangement.spacedBy(spacing.labelGap),
    ) {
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
            ActionButtonBase(
                onClick = onTransfer,
                modifier = Modifier.height(transferHeight).graphicsLayer {
                    val scale = 1f - transferPress.value * .05f
                    scaleX = scale
                    scaleY = scale
                },
                shape = LedgerStyle.shapes.pill,
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface, contentColor = colors.textPrimary),
                elevation = null,
                contentPadding = PaddingValues(horizontal = spacing.extraLarge),
                interactionSource = transferInteractionSource,
                interaction = UiInteractionKind.Navigation,
                showPressFeedback = false,
            ) {
                Text(stringResource(R.string.ui_transfer), style = LedgerStyle.typography.button)
            }
        }
    }
}
