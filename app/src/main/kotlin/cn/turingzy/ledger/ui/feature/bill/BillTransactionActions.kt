package cn.turingzy.ledger.ui.feature.bill

import cn.turingzy.ledger.ui.LocalGeneralOptions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.transaction.TransactionBatchChange
import cn.turingzy.ledger.model.transaction.TransactionDetail
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.component.navigation.LocalBottomBarContentPadding
import cn.turingzy.ledger.ui.feature.bill.component.BillActionPicker
import cn.turingzy.ledger.ui.feature.bill.component.BillCopyDialog
import cn.turingzy.ledger.ui.feature.bill.component.BillDeleteDialog
import cn.turingzy.ledger.ui.feature.bill.component.BillSelectionBar
import cn.turingzy.ledger.ui.feature.bill.component.BillSelectionBarPadding
import cn.turingzy.ledger.ui.feature.bill.component.BillSwipeRow
import cn.turingzy.ledger.ui.feature.bill.detail.TransactionDetailsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * 账单交互操作协调组件。
 *
 * 统一管理账单记录的侧滑操作、批量操作及复制和删除确认。
 *
 * @param groupedRows 按天分组的交易列表。
 * @param ungroupedRows 未分组的交易列表（例如搜索结果中），默认空列表。
 * @param viewModel 账单 ViewModel。
 * @param transactionViewModel 交易详情与编辑 ViewModel。
 * @param snackbarHostState 用于提示操作失败等信息的 [SnackbarHostState]。
 * @param onSelectionVisibleChange 批量多选状态（显示/隐藏底栏）变更回调。
 * @param timeText 自定义行内时间文本，例如分析弹窗的日期和时间。
 * @param rowContent 需要保留账户原币和资金方向时，自定义交易行内容。
 * @param content 内容插槽，接收包装好的自定义交易行渲染组件。
 */
@Composable
internal fun BillTransactionActions(
    groupedRows: Collection<List<TransactionDetail>> = emptyList(),
    ungroupedRows: List<TransactionDetail> = emptyList(),
    viewModel: BillViewModel,
    transactionViewModel: TransactionDetailsViewModel,
    snackbarHostState: SnackbarHostState,
    onSelectionVisibleChange: (Boolean) -> Unit = {},
    timeText: ((TransactionDetail) -> String)? = null,
    rowContent: (@Composable (TransactionDetail, Modifier) -> Unit)? = null,
    content: @Composable (@Composable (detail: TransactionDetail, roundTop: Boolean, roundBottom: Boolean) -> Unit) -> Unit,
) {
    var selection by remember { mutableStateOf<Set<Long>?>(null) }
    var swipeId by remember { mutableStateOf<Long?>(null) }
    var picker by remember { mutableStateOf<BillActionPicker?>(null) }
    var deleteIds by remember { mutableStateOf<Set<Long>?>(null) }
    var copyId by remember { mutableStateOf<Long?>(null) }
    var applying by remember { mutableStateOf(false) }
    val transactions = remember(groupedRows, ungroupedRows) {
        (groupedRows.flatten() + ungroupedRows).associateBy { it.transaction.id }
    }
    val selecting = selection != null
    val selectedIds = selection.orEmpty().intersect(transactions.keys)
    val updateSelectionVisibility by rememberUpdatedState(onSelectionVisibleChange)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val failureMessage = stringResource(R.string.bill_action_failed)

    LaunchedEffect(selecting) { updateSelectionVisibility(selecting) }
    DisposableEffect(Unit) { onDispose { updateSelectionVisibility(false) } }
    LaunchedEffect(transactions.keys) {
        if (selecting) selection = selectedIds
        if (swipeId !in transactions.keys) swipeId = null
        if (copyId !in transactions.keys) copyId = null
    }

    BackHandler(enabled = selecting) {
        if (!applying) selection = null
    }

    fun runAction(action: suspend () -> Unit) {
        if (applying) return
        applying = true
        picker = null
        deleteIds = null
        copyId = null
        scope.launch {
            try {
                action()
                swipeId = null
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Unable to complete a bill action")
                scope.launch { snackbarHostState.showSnackbar(failureMessage) }
            } finally {
                applying = false
            }
        }
    }

    fun apply(ids: Set<Long>, change: TransactionBatchChange) {
        if (ids.isEmpty()) return
        runAction {
            viewModel.applyBatch(ids, change)
            selection = selection?.minus(ids)?.takeIf { it.isNotEmpty() }
        }
    }

    val bottomPadding = if (selecting) BillSelectionBarPadding else LocalBottomBarContentPadding.current
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBottomBarContentPadding provides bottomPadding) {
            content { detail, roundTop, roundBottom ->
                val id = detail.transaction.id
                BillSwipeRow(
                    detail = detail,
                    showDate = ungroupedRows.isNotEmpty(),
                    timeText = timeText?.invoke(detail),
                    rowContent = rowContent,
                    roundTop = roundTop,
                    roundBottom = roundBottom,
                    selecting = selecting,
                    selected = id in selectedIds,
                    enabled = !applying,
                    revealed = swipeId == id,
                    onRevealChange = { reveal ->
                        if (reveal) swipeId = id else if (swipeId == id) swipeId = null
                    },
                    onClick = {
                        when {
                            selecting -> selection = if (id in selectedIds) selectedIds - id else selectedIds + id
                            swipeId != null -> swipeId = null
                            else -> transactionViewModel.selectTransaction(id)
                        }
                    },
                    onLongClick = {
                        if (!selecting) {
                            swipeId = null
                            focusManager.clearFocus()
                            selection = setOf(id)
                        }
                    },
                    onCopy = {
                        swipeId = null
                        copyId = id
                    },
                    onEdit = {
                        swipeId = null
                        transactionViewModel.selectTransaction(id)
                    },
                    onDelete = {
                        swipeId = null
                        deleteIds = setOf(id)
                    },
                )
            }
        }
        if (selecting) BillSelectionBar(
            selectedCount = selectedIds.size,
            allSelected = selectedIds.isNotEmpty() && selectedIds.size == transactions.size,
            enabled = !applying,
            onSelectAll = { select -> selection = if (select) transactions.keys.toSet() else emptySet() },
            onSelectAccount = { picker = BillActionPicker.Account },
            onSelectCategory = { picker = BillActionPicker.Category },
            onDelete = { deleteIds = selectedIds },
            onCancel = { selection = null },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }

    val selectedPicker = picker
    if (selectedPicker != null) {
        val details = selectedIds.mapNotNull(transactions::get)
        val accounts = viewModel.accounts.collectAsStateWithLifecycle().value.orEmpty()
        val categories by viewModel.categories.collectAsStateWithLifecycle()
        val options = remember(details, accounts, categories) { billBatchOptions(details, accounts, categories) }
        selectedPicker.Sheet(
            accounts = accounts.filter { it.account.id in options.accounts },
            categories = categories.filter { it.category.id in options.categories }.sortedBy { it.category.sortOrder },
            accountCount = { options.accounts[it].orEmpty().size },
            categoryCount = { options.categories[it].orEmpty().size },
            selectedCount = selectedIds.size,
            type = details.firstOrNull()?.transaction?.type ?: TransactionType.EXPENSE,
            onDismiss = { picker = null },
            onSelect = { change ->
                val ids = when (change) {
                    is TransactionBatchChange.Account -> options.accounts[change.accountId].orEmpty()
                    is TransactionBatchChange.Category -> options.categories[change.categoryId].orEmpty()
                    TransactionBatchChange.Delete -> selectedIds
                }
                apply(ids, change)
            },
        )
    }
    deleteIds?.let { ids ->
        BillDeleteDialog(
            count = ids.size,
            onDismiss = { deleteIds = null },
            onConfirm = { apply(ids, TransactionBatchChange.Delete) },
        )
    }
    copyId?.let(transactions::get)?.transaction?.let { source ->
        val useCurrentTime = LocalGeneralOptions.current.copyWithCurrentTime
        BillCopyDialog(
            useCurrentTime = useCurrentTime,
            onDismiss = { copyId = null },
            onConfirm = {
                val copyTime = if (useCurrentTime) System.currentTimeMillis() else source.transactionTime
                runAction { viewModel.copyTransaction(source, copyTime) }
            },
        )
    }
}
