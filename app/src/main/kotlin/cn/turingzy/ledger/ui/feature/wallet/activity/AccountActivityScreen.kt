package cn.turingzy.ledger.ui.feature.wallet.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.resolveBuiltInAppearance
import cn.turingzy.ledger.model.transaction.DateFilterType
import cn.turingzy.ledger.model.transaction.TransactionDetail
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.CenteredEmptyStateBase
import cn.turingzy.ledger.ui.component.base.PageScaffoldBase
import cn.turingzy.ledger.ui.component.biz.LocalCurrencyBiz
import cn.turingzy.ledger.ui.component.biz.TransactionGroupHeaderBiz
import cn.turingzy.ledger.ui.component.biz.TransactionGroupRowBiz
import cn.turingzy.ledger.ui.component.biz.TransactionRowBiz
import cn.turingzy.ledger.ui.component.biz.categoryGlyphBiz
import cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton
import cn.turingzy.ledger.ui.component.input.SegmentedControl
import cn.turingzy.ledger.ui.component.navigation.LocalBottomBarContentPadding
import cn.turingzy.ledger.ui.component.picker.PeriodPickerPill
import cn.turingzy.ledger.ui.component.picker.PeriodPickerPillHeight
import cn.turingzy.ledger.ui.component.picker.PeriodNavigationArrow
import cn.turingzy.ledger.ui.component.picker.PeriodPickerSheet
import cn.turingzy.ledger.ui.component.picker.periodLabel
import cn.turingzy.ledger.ui.feature.analytics.component.StatisticsMetric
import cn.turingzy.ledger.ui.feature.bill.BillTransactionActions
import cn.turingzy.ledger.ui.feature.bill.BillViewModel
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsScreen
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsViewModel
import cn.turingzy.ledger.ui.feature.wallet.WalletSectionHeading
import cn.turingzy.ledger.ui.feature.wallet.WalletViewModel
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountCardFaceDialog
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountFormInput
import cn.turingzy.ledger.ui.theme.LedgerStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 钱包的全屏账户子页，统一按所选月或年组织余额和原币交易。 */
@Composable
internal fun AccountActivityScreen(
    onBack: () -> Unit,
    walletViewModel: WalletViewModel,
    viewModel: AccountActivityViewModel = hiltViewModel(),
    detailViewModel: TransactionDetailsViewModel = hiltViewModel(),
    billViewModel: BillViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val account = state?.account
    val walletTemplates by walletViewModel.templates.collectAsStateWithLifecycle()
    val templates = walletTemplates.orEmpty()
    val focusManager = LocalFocusManager.current
    val persistedNumber = (account?.cardDetails?.number ?: account?.cardNumber?.takeLast(4)).orEmpty().filter { it in '0'..'9' }
    var draft by remember(account?.id, account?.name, account?.templateId, persistedNumber) {
        mutableStateOf(account?.let {
            AccountFormInput(name = it.name, type = it.type, cardNumber = persistedNumber, templateId = it.templateId)
        })
    }
    val input = draft
    val numberChanged = input != null && input.cardNumber != persistedNumber
    val nameChanged = input != null && account != null && input.name.trim() != account.name.trim()
    val faceChanged = input != null && account != null && input.templateId != account.templateId
    var lastEditedField by remember(account?.id) { mutableStateOf<AccountDetailField?>(null) }
    val changedFields = listOfNotNull(
        AccountDetailField.CardFace.takeIf { faceChanged },
        AccountDetailField.Name.takeIf { nameChanged },
        AccountDetailField.CardNumber.takeIf { numberChanged },
    )
    val saveField = lastEditedField?.takeIf { it in changedFields } ?: changedFields.firstOrNull()
    val invalidName = nameChanged && !input.nameValid
    val invalidNumber = numberChanged && !input.cardNumberValid
    val update = if (saveField != null && input != null && account != null) {
        input.toUpdatedAccountOrNull(account, templates)
    } else null
    var savingDetails by remember(account?.id, account?.name, account?.templateId, persistedNumber) {
        mutableStateOf(false)
    }
    var selectingCardFace by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }
    var pendingIncluded by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(account?.includeInTotal, pendingIncluded) {
        if (account?.includeInTotal == pendingIncluded) pendingIncluded = null
    }
    val saveError = stringResource(R.string.wallet_account_save_failed)
    val deleteError = stringResource(R.string.ui_operation_failed_please_try_again)
    val excludedNotice = stringResource(R.string.wallet_account_excluded_from_total)
    val excludedSnackbar = snackbar.currentSnackbarData?.takeIf { it.visuals.message == excludedNotice }
    LaunchedEffect(excludedSnackbar) {
        if (excludedSnackbar != null) {
            delay(3_000)
            excludedSnackbar.dismiss()
        }
    }
    val list = rememberLazyListState()
    val scrolled by remember(list) {
        derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 }
    }
    val zone = ZoneId.systemDefault()
    var selectingDate by rememberSaveable { mutableStateOf(false) }
    val period = state?.period ?: DateFilterType.MONTH
    val yearly = period == DateFilterType.YEAR
    val activity = state?.activity

    fun saveDraft() {
        if (update == null || savingDetails) return
        focusManager.clearFocus()
        savingDetails = true
        scope.launch {
            try {
                viewModel.saveDetails(update, numberChanged)
            } catch (error: CancellationException) {
                savingDetails = false
                throw error
            } catch (_: Exception) {
                savingDetails = false
                snackbar.showSnackbar(saveError)
            }
        }
    }

    CompositionLocalProvider(LocalBottomBarContentPadding provides 0.dp) {
        BillTransactionActions(
            groupedRows = activity?.groupedTransactions?.values.orEmpty(),
            viewModel = billViewModel,
            transactionViewModel = detailViewModel,
            snackbarHostState = snackbar,
            rowContent = { detail, modifier ->
                if (account != null) {
                    AccountActivityTransaction(detail, account.id, account.currency, zone, modifier)
                }
            },
        ) { transactionRow ->
            Box(Modifier.fillMaxSize()) {
                PageScaffoldBase(
                    title = stringResource(R.string.wallet_account_details),
                    onBack = onBack,
                    closeInsteadOfBack = true,
                    scrolled = scrolled,
                    actions = {
                        if (account != null) {
                            TopBarIconButton(
                                MaterialSymbols.Delete,
                                stringResource(R.string.ui_delete_account),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                                contentColor = LedgerStyle.colors.destructive,
                                enabled = !savingDetails && !deletingAccount,
                                onClick = {
                                    focusManager.clearFocus()
                                    confirmingDelete = true
                                },
                            )
                        }
                    },
                ) { pagePadding ->
                    val spacing = LedgerStyle.spacing
                    LazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = spacing.pageHorizontal, end = spacing.pageHorizontal,
                            top = pagePadding.calculateTopPadding() + spacing.extraSmall,
                            bottom = spacing.block + LocalBottomBarContentPadding.current,
                        ),
                    ) {
                        if (state == null || activity == null || account == null) {
                            if (state != null) item {
                                CenteredEmptyStateBase(stringResource(R.string.wallet_account_unavailable), Modifier.height(160.dp))
                            }
                            return@LazyColumn
                        }
                        item(key = "account_sections") {
                            Column(
                                modifier = Modifier.padding(top = spacing.medium),
                                verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
                            ) {
                                if (input != null) {
                                    val template = templates.firstOrNull { it.id == input.templateId }
                                    AccountDetailsRow(
                                        input = input,
                                        template = template.resolveBuiltInAppearance(templates),
                                        editable = !savingDetails,
                                        nameError = invalidName,
                                        cardNumberError = invalidNumber,
                                        includedInTotal = pendingIncluded ?: account.includeInTotal,
                                        saveAfter = saveField,
                                        saveEnabled = update != null && !savingDetails,
                                        onSave = ::saveDraft,
                                        onNameChange = {
                                            draft = draft?.copy(name = it)
                                            lastEditedField = AccountDetailField.Name
                                        },
                                        onCardNumberChange = {
                                            draft = draft?.copy(cardNumber = it)
                                            lastEditedField = AccountDetailField.CardNumber
                                        },
                                        onChooseCardFace = {
                                            focusManager.clearFocus()
                                            selectingCardFace = true
                                        },
                                        onIncludedInTotalChange = { included ->
                                            if (pendingIncluded == null) {
                                                pendingIncluded = included
                                                scope.launch {
                                                    try {
                                                        viewModel.setIncludedInTotal(included)
                                                        if (!included) snackbar.showSnackbar(excludedNotice, duration = SnackbarDuration.Indefinite)
                                                    } catch (error: CancellationException) {
                                                        pendingIncluded = null
                                                        throw error
                                                    } catch (_: Exception) {
                                                        pendingIncluded = null
                                                        snackbar.showSnackbar(saveError)
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }
                                AccountPeriodControls(
                                    period, state.date, onPeriodChange = viewModel::selectPeriod,
                                    onDateClick = { selectingDate = true }, onStep = viewModel::stepPeriod,
                                )
                                AccountPeriodSummary(activity, account.currency)
                                AccountBalanceChart(activity.balances, account.currency, yearly)
                                WalletSectionHeading(stringResource(R.string.wallet_account_transactions))
                            }
                        }
                        if (activity.groupedTransactions.isEmpty()) item(key = "empty_transactions") {
                            CenteredEmptyStateBase(stringResource(R.string.ui_no_transactions), Modifier.height(88.dp))
                        }
                        activity.groupedTransactions.entries.forEachIndexed { index, (day, rows) ->
                            item(key = "date:$day") {
                                TransactionGroupHeaderBiz(
                                    day, summary = "",
                                    modifier = Modifier.padding(top = if (index == 0) spacing.none else spacing.sectionGap, bottom = spacing.medium),
                                )
                            }
                            itemsIndexed(rows, key = { _, detail -> detail.transaction.id }) { index, detail ->
                                val first = index == 0
                                val last = index == rows.lastIndex
                                TransactionGroupRowBiz(first, last) {
                                    transactionRow(detail, first, last)
                                }
                            }
                        }
                    }
                }
                SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        .padding(bottom = LocalBottomBarContentPadding.current),
                )
            }
        }
    }
    if (confirmingDelete && account != null) {
        BaseAlertDialog(
            onDismissRequest = { if (!deletingAccount) confirmingDelete = false },
            onConfirm = {
                if (!deletingAccount) {
                    deletingAccount = true
                    scope.launch {
                        try {
                            viewModel.deleteAccount()
                            confirmingDelete = false
                            onBack()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            confirmingDelete = false
                            snackbar.showSnackbar(deleteError)
                        } finally {
                            deletingAccount = false
                        }
                    }
                }
            },
            confirmLabel = stringResource(R.string.bill_delete_action),
            confirmEnabled = !deletingAccount,
            destructive = true,
            title = { Text(stringResource(R.string.ui_delete_account)) },
            text = { Text(stringResource(R.string.wallet_delete_account_confirmation, account.name)) },
        )
    }
    if (selectingCardFace && input != null) {
        AccountCardFaceDialog(
            templates = templates,
            selectedId = input.templateId,
            onDismiss = { selectingCardFace = false },
            onConfirm = {
                draft = draft?.copy(templateId = it)
                lastEditedField = AccountDetailField.CardFace
                selectingCardFace = false
            },
            onCreate = walletViewModel::createCardFace,
        )
    }
    if (selectingDate && state != null && account != null) {
        PeriodPickerSheet(
            type = period,
            initialDate = state.date,
            onDismiss = { selectingDate = false },
            onSelect = { _, selected -> viewModel.selectDate(selected) },
            showViewSelector = false,
        )
    }
    TransactionDetailsScreen(
        onLoadFailure = { message -> scope.launch { snackbar.showSnackbar(message) } },
        viewModel = detailViewModel,
    )
}

/** 周期胶囊与月年切换对应同一份日期选择。 */
@Composable
private fun AccountPeriodControls(
    period: DateFilterType,
    date: LocalDate,
    onPeriodChange: (DateFilterType) -> Unit,
    onDateClick: () -> Unit,
    onStep: (Long) -> Unit,
) {
    val month = period == DateFilterType.MONTH
    Row(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PeriodPickerPill(
                periodLabel(period, date), onDateClick,
                modifier = Modifier.weight(1f, fill = false).height(PeriodPickerPillHeight),
                description = stringResource(if (month) R.string.ui_select_month else R.string.ui_select_year),
                trailingIcon = MaterialSymbols.DateRange,
                tabularDigits = month,
            )
            PeriodNavigationArrow(false, { onStep(-1L) })
            PeriodNavigationArrow(true, { onStep(1L) })
        }
        SegmentedControl(
            labels = listOf(stringResource(R.string.ui_month), stringResource(R.string.ui_year)),
            selectedIndex = if (month) 0 else 1,
            onSelect = { onPeriodChange(if (it == 0) DateFilterType.MONTH else DateFilterType.YEAR) },
            modifier = Modifier.width(94.dp),
            height = PeriodPickerPillHeight,
            emphasizeSelection = false,
        )
    }
}

/** 汇总按账户原币显示期间收支和两者差额。 */
@Composable
private fun AccountPeriodSummary(activity: AccountPeriodActivity, currency: String) {
    CompositionLocalProvider(LocalCurrencyBiz provides currency) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.small)) {
            listOf(R.string.ui_expense to activity.expense, R.string.ui_income to activity.income,
                R.string.ui_balance to activity.income - activity.expense).forEach { (label, value) ->
                StatisticsMetric(
                    stringResource(label), value, Modifier.weight(1f),
                    background = LedgerStyle.colors.surface, useGrouping = true,
                )
            }
        }
    }
}

/** 流水按当前账户的资金方向显示金额，转入使用目标账户的到账金额。 */
@Composable
private fun AccountActivityTransaction(
    detail: TransactionDetail,
    accountId: Long,
    currency: String,
    zone: ZoneId,
    modifier: Modifier,
) {
    val tx = detail.transaction
    val delta = tx.accountDelta(accountId)
    val clock = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val type = if (tx.type != TransactionType.TRANSFER) tx.type else if (tx.toAccountId == accountId) TransactionType.INCOME else TransactionType.EXPENSE
    TransactionRowBiz(
        categoryName = detail.category.category.name,
        timeText = Instant.ofEpochMilli(tx.transactionTime).atZone(zone).format(clock),
        note = tx.note,
        amount = abs(delta),
        type = type,
        icon = detail.category.icon.categoryGlyphBiz(),
        currency = currency,
        primaryCurrency = currency,
        modifier = modifier,
    )
}
