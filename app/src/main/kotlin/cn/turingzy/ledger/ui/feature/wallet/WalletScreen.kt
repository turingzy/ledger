package cn.turingzy.ledger.ui.feature.wallet

import cn.turingzy.ledger.ui.component.biz.LocalWalletAccountPreferences

import android.net.Uri
import cn.turingzy.ledger.ui.feature.wallet.component.SwipeableBankCardDeck
import cn.turingzy.ledger.ui.feature.wallet.component.WalletAccountInfo
import cn.turingzy.ledger.ui.feature.wallet.sheet.WalletAddAccountSheet
import cn.turingzy.ledger.ui.component.base.ScrollTitleContainerBase
import androidx.compose.foundation.lazy.rememberLazyListState
import cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.CardBase
import cn.turingzy.ledger.ui.component.base.LoadingSkeletonBlock
import cn.turingzy.ledger.ui.component.base.PageFrameBase
import cn.turingzy.ledger.ui.component.base.PrimaryPageHeaderBase
import cn.turingzy.ledger.ui.component.base.rememberShowLoadingSkeleton
import cn.turingzy.ledger.ui.component.biz.MissingExchangeRateNoticeBiz
import cn.turingzy.ledger.ui.interaction.rememberUiAction
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.theme.LedgerStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import cn.turingzy.ledger.ui.component.navigation.LocalBottomBarContentPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.ui.component.card.summary.SummaryCard
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardContent
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardHeight
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.account.CardTemplate

/**
 * 钱包页面根 Composable。
 *
 * 负责收集钱包数据状态及卡片外观状态，并协调账户新增、详情/修改、删除及背景设置等操作。
 *
 * @param modifier 外部修饰符
 * @param viewModel 钱包业务逻辑 ViewModel
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    onOpenAccount: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: WalletViewModel = hiltViewModel(),
) {
    val cardViewModel: WalletCardViewModel = hiltViewModel()
    val cardUiState by cardViewModel.uiState.collectAsStateWithLifecycle()
    val background = remember(cardUiState.background) { cardUiState.background?.asImageBitmap() }
    val snackbarHostState = remember { SnackbarHostState() }
    val accountSaveError = stringResource(R.string.wallet_account_save_failed)
    LaunchedEffect(viewModel, accountSaveError) {
        viewModel.accountSaveErrors.collect { snackbarHostState.showSnackbar(accountSaveError) }
    }
    LaunchedEffect(cardUiState.error) {
        val error = cardUiState.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(error)
        cardViewModel.clearError()
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val accounts by viewModel.accountCards.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val refreshingRates by viewModel.refreshingRates.collectAsStateWithLifecycle()

    var addingAccount by rememberSaveable { mutableStateOf(false) }

    WalletContent(
        uiState = uiState,
        accounts = accounts,
        templates = templates.orEmpty(),
        onAddAccountClick = { addingAccount = true },
        onOpenAccount = { onOpenAccount(it.id) },
        onUpdateAccount = viewModel::updateAccountInfo,
        onDeleteAccount = viewModel::deleteAccount,
        onCreateCardFace = viewModel::createCardFace,
        onRetryExchangeRates = viewModel::retryExchangeRates,
        refreshingRates = refreshingRates,
        modifier = modifier,
        cardBackground = background,
        cardSettingsEnabled = !cardUiState.loading && !cardUiState.importing,
        onCardBackgroundSelected = cardViewModel::importBackground,
        snackbarHostState = snackbarHostState,
        // 新增账户弹窗自行避让键盘，钱包列表只避让系统栏和刘海。
        windowInsets = if (addingAccount) WindowInsets.systemBars.union(WindowInsets.displayCutout) else WindowInsets.safeDrawing,
    )

    if (addingAccount) {
        WalletAddAccountSheet(onDismiss = { addingAccount = false }, viewModel = viewModel)
    }
}

/**
 * 钱包页面主内容区域。
 *
 * 展示顶部标题、新增账户入口、资产汇总卡片以及账户卡片叠放列表。
 *
 * @param uiState 钱包页面状态
 * @param onAddAccountClick 点击新增账户回调
 * @param onOpenAccount 点击轮播主卡时前往账户流水子页。
 * @param modifier 外部修饰符
 * @param cardBackground 汇总卡片自定义背景图
 * @param cardSettingsEnabled 是否允许修改卡片设置
 * @param onCardBackgroundSelected 选中卡片背景图片后的回调。
 * @param snackbarHostState 轻量消息提示状态
 * @param windowInsets 钱包主内容需要避让的窗口内边距。
 * @param accounts 先于汇总就绪的账户列表，null 表示首次读取中。
 * @param templates 钱包账户可选的卡面模板。
 */
@Composable
fun WalletContent(
    uiState: WalletUiState,
    onAddAccountClick: () -> Unit,
    onOpenAccount: (Account) -> Unit,
    modifier: Modifier = Modifier,
    cardBackground: ImageBitmap? = null,
    cardSettingsEnabled: Boolean = true,
    onCardBackgroundSelected: (Uri) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onUpdateAccount: (Account) -> Unit = {},
    onDeleteAccount: (Long) -> Unit = {},
    onCreateCardFace: (suspend (CardTemplate) -> Long?)? = null,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    onRetryExchangeRates: (() -> Unit)? = null,
    refreshingRates: Boolean = false,
    accounts: List<AccountWithTemplate>? = (uiState as? WalletUiState.Success)?.accounts,
    templates: List<CardTemplate> = (uiState as? WalletUiState.Success)?.templates.orEmpty(),
) {
    val textResources = LocalResources.current
    val bottomBarPadding = LocalBottomBarContentPadding.current
    val summary = uiState as? WalletUiState.Success
    val showSkeleton = rememberShowLoadingSkeleton(summary == null)
    val accountPreferences = LocalWalletAccountPreferences.current
    val orderedAccounts = remember(accounts, accountPreferences.order) { accounts?.let(accountPreferences::sort) }
    val listState = rememberLazyListState()
    PageFrameBase(modifier, windowInsets = windowInsets) {
        ScrollTitleContainerBase(
            title = textResources.getString(R.string.ui_wallet),
            scrollOffset = {
                if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset
                else Int.MAX_VALUE
            },
            onScrollToTop = { listState.animateScrollToItem(0) },
        ) { scrollModifier ->
            LazyColumn(
                state = listState,
                modifier = scrollModifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LedgerStyle.spacing.pageHorizontal, end = LedgerStyle.spacing.pageHorizontal,
                    top = LedgerStyle.spacing.extraSmall,
                    bottom = LedgerStyle.spacing.block + bottomBarPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap),
            ) {
                item(key = "header_and_hero") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.labelGap),
                    ) {
                        PrimaryPageHeaderBase(title = textResources.getString(R.string.ui_wallet)) {
                            TopBarIconButton(
                                imageVector = MaterialSymbols.AddCard,
                                contentDescription = textResources.getString(R.string.ui_add_account),
                                onClick = rememberUiAction(onAddAccountClick, UiInteractionKind.Navigation),
                            )
                        }
                        when {
                            summary == null && showSkeleton -> WalletSummarySkeleton()
                            summary == null -> Spacer(Modifier.height(SummaryCardHeight))
                            summary.amountsAvailable -> WalletHeroCard(
                                totalAsset = summary.totals.assets,
                                totalExpense = summary.totals.expense,
                                totalIncome = summary.totals.income,
                                currency = summary.totals.currency,
                                background = cardBackground,
                                settingsEnabled = cardSettingsEnabled,
                                onBackgroundSelected = onCardBackgroundSelected,
                            )
                            else -> MissingExchangeRateNoticeBiz(refreshing = refreshingRates, onRetry = onRetryExchangeRates)
                        }
                    }
                }
                if (orderedAccounts != null) item(key = "accounts_section") {
                    // 循环卡组保留当前卡片时，调换两张卡的位置可能看不出变化。改排序后从首张卡开始。
                    key(accountPreferences.order) {
                        var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
                        val selectedIndex = orderedAccounts.indexOfFirst { it.account.id == selectedAccountId }.coerceAtLeast(0)
                        val selectedAccount = orderedAccounts.getOrNull(selectedIndex)
                        Column(verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium)) {
                            WalletSectionHeading(
                                title = stringResource(R.string.ui_account),
                                position = if (orderedAccounts.size > 1) {
                                    stringResource(R.string.wallet_account_position, selectedIndex + 1, orderedAccounts.size)
                                } else null,
                            )
                            SwipeableBankCardDeck(
                                accounts = orderedAccounts,
                                templates = templates,
                                selectedAccountId = selectedAccountId,
                                onSelectedAccountChange = { selectedAccountId = it },
                                onOpenAccount = onOpenAccount,
                            )
                            if (selectedAccount != null) key(selectedAccount.account.id) {
                                WalletAccountInfo(selectedAccount, templates, onUpdateAccount, onDeleteAccount, onCreateCardFace)
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            snackbarHostState,
            Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBarPadding),
        )
    }
}

/** 保留汇总卡片高度，让已经加载的账户卡片在资产汇总就绪时保持原位。 */
@Composable
private fun WalletSummarySkeleton() {
    val loading = stringResource(R.string.ui_loading_wallet_summary)
    CardBase(
        modifier = Modifier.height(SummaryCardHeight).semantics {
            contentDescription = loading
            liveRegion = LiveRegionMode.Polite
        },
        shape = LedgerStyle.shapes.summaryCard,
        outlined = true,
        contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.cardPadding, vertical = LedgerStyle.spacing.medium),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.small)) {
                LoadingSkeletonBlock(Modifier.width(56.dp).height(10.dp))
                LoadingSkeletonBlock(Modifier.width(126.dp).height(22.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap)) {
                repeat(2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.small)) {
                        LoadingSkeletonBlock(Modifier.width(44.dp).height(8.dp))
                        LoadingSkeletonBlock(Modifier.width(74.dp).height(13.dp))
                    }
                }
            }
        }
    }
}

/** 钱包主页面和账户子页共用的区块标题。 */
@Composable
internal fun WalletSectionHeading(title: String, position: String? = null) {
    Row(
        Modifier.fillMaxWidth().height(LedgerStyle.dimensions.compactIconButton).padding(horizontal = LedgerStyle.spacing.extraSmall),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = LedgerStyle.typography.transactionTitle.fontSize,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (position != null) {
            Text(position, style = LedgerStyle.typography.amountSmall, color = LedgerStyle.colors.textSecondary)
        }
    }
}

/**
 * 钱包顶部总资产概览卡片。
 *
 * 显示总资产、总支出与总收入，支持隐藏金额和自定义卡片背景图片。
 *
 * @param totalAsset 总资产金额（单位：分）
 * @param totalExpense 总支出金额（单位：分）
 * @param totalIncome 总收入金额（单位：分）
 * @param modifier 外部修饰符
 * @param background 卡片自定义背景位图
 * @param settingsEnabled 是否启用卡片背景及外观设置
 * @param onBackgroundSelected 选中卡片背景图片后的回调。
 * @param currency 币种代码，默认为 "CNY"
 */
@Composable
fun WalletHeroCard(
    totalAsset: Long,
    totalExpense: Long,
    totalIncome: Long,
    modifier: Modifier = Modifier,
    background: ImageBitmap? = null,
    settingsEnabled: Boolean = true,
    onBackgroundSelected: (Uri) -> Unit = {},
    currency: String = "CNY",
) {
    val textResources = LocalResources.current
    var amountsHidden by rememberSaveable { mutableStateOf(false) }
    SummaryCard(
        modifier = modifier,
        defaultBackgroundRes = R.drawable.bg_wallet_card,
        background = background,
        settingsEnabled = settingsEnabled,
        onBackgroundSelected = onBackgroundSelected,
    ) { activeFace ->
        key(currency) {
            SummaryCardContent(
                title = textResources.getString(cn.turingzy.ledger.R.string.ui_total_assets),
                amount = totalAsset,
                amountsHidden = amountsHidden,
                onToggleAmounts = { amountsHidden = !amountsHidden },
                leftAmount = totalExpense,
                rightAmount = totalIncome,
                currency = currency,
                leftLabel = textResources.getString(cn.turingzy.ledger.R.string.ui_total_expenses),
                rightLabel = textResources.getString(cn.turingzy.ledger.R.string.ui_total_income),
                activeFace = activeFace,
            )
        }
    }
}
