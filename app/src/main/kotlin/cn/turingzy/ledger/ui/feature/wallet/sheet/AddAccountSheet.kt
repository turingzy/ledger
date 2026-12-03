package cn.turingzy.ledger.ui.feature.wallet.sheet

import cn.turingzy.ledger.ui.component.base.KeepActivityWindowStationaryDuringIme
import cn.turingzy.ledger.ui.component.base.ModalBottomSheetBase
import cn.turingzy.ledger.ui.component.base.keepSheetAnchorDuringIme
import cn.turingzy.ledger.ui.component.base.rememberSheetDismiss
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.ui.feature.wallet.WalletViewModel
import cn.turingzy.ledger.ui.feature.wallet.WalletUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.theme.LedgerTheme

/** 从钱包或账户选择器打开同一套账户创建和卡面保存流程。 */
@Composable
internal fun WalletAddAccountSheet(onDismiss: () -> Unit, viewModel: WalletViewModel = hiltViewModel()) {
    val wallet by viewModel.uiState.collectAsStateWithLifecycle()
    AddAccountSheet(
        onDismissRequest = onDismiss,
        onConfirm = viewModel::createAccount,
        templates = (wallet as? WalletUiState.Success)?.templates.orEmpty(),
        onCreateCardFace = viewModel::createCardFace,
    )
}

/**
 * 新增账户底部弹窗。
 *
 * 包装 [AddAccountSheetContent]，提供弹窗展开/收起过渡动画及输入法弹起锚定适配。
 *
 * @param onDismissRequest 关闭弹窗请求回调
 * @param onConfirm 确认创建账户回调
 * @param modifier 外部修饰符
 * @param templates 可用的卡面模板列表
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountSheet(
    onDismissRequest: () -> Unit,
    onConfirm: suspend (Account) -> Unit,
    modifier: Modifier = Modifier,
    templates: List<CardTemplate> = emptyList(),
    onCreateCardFace: (suspend (CardTemplate) -> Long?)? = null,
) {
    KeepActivityWindowStationaryDuringIme()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !saving },
    )
    val dismiss = rememberSheetDismiss(sheetState, onDismissRequest)

    ModalBottomSheetBase(
        contentHandlesInsets = true,
        onDismissRequest = dismiss::onHidden,
        sheetState = sheetState,
        modifier = modifier.keepSheetAnchorDuringIme(),
    ) {
        AddAccountSheetContent(
            onConfirm = { account ->
                if (!saving && !saved && sheetState.targetValue != SheetValue.Hidden) {
                    saving = true
                    saveFailed = false
                    scope.launch {
                        try {
                            onConfirm(account)
                            saved = true
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            saveFailed = true
                        } finally {
                            saving = false
                        }
                        if (saved) dismiss.close()
                    }
                }
            },
            templates = templates,
            onCreateCardFace = onCreateCardFace,
            onDismiss = { if (!saving) dismiss.close() },
            saving = saving || saved,
            saveFailed = saveFailed,
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun AddAccountSheetContentPreview() {
    LedgerTheme {
        AddAccountSheetContent(onConfirm = {})
    }
}
