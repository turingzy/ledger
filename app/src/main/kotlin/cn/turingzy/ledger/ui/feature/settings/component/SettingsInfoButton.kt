package cn.turingzy.ledger.ui.feature.settings.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import cn.turingzy.ledger.R
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardIconButton
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 标题旁的说明按钮，清除输入焦点后打开只有确定按钮的对话框。 */
@Composable
internal fun SettingsInfoButton(title: String, message: String) {
    val focusManager = LocalFocusManager.current
    var showInfo by rememberSaveable { mutableStateOf(false) }
    SummaryCardIconButton(
        imageVector = MaterialSymbols.Info,
        contentDescription = title,
        onClick = {
            focusManager.clearFocus()
            showInfo = true
        },
        modifier = Modifier.size(LedgerStyle.icons.default),
        containerColor = Color.Transparent,
        contentColor = LedgerStyle.colors.textSecondary,
        iconSize = LedgerStyle.icons.small,
    )
    if (showInfo) BaseAlertDialog(
        onDismissRequest = { showInfo = false },
        onConfirm = { showInfo = false },
        confirmLabel = stringResource(R.string.ui_ok),
        showCancel = false,
        title = { Text(title) },
        text = { Text(message) },
    )
}
