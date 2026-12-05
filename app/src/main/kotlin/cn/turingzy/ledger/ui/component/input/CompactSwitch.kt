package cn.turingzy.ledger.ui.component.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberUiEvent
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 设置行使用紧凑的开关外观，点击区域保留标准触控尺寸。 */
@Composable
internal fun CompactSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(LedgerStyle.dimensions.touchTarget).toggleable(
            value = checked,
            role = Role.Switch,
            interactionSource = null,
            indication = null,
            onValueChange = rememberUiEvent(onCheckedChange, UiInteractionKind.Selection),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.wrapContentSize(unbounded = true).scale(0.72f),
        )
    }
}
