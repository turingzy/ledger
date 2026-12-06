package cn.turingzy.ledger.ui.feature.settings.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import cn.turingzy.ledger.ui.component.base.CardBase
import cn.turingzy.ledger.ui.component.base.ListRowBase
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.component.MaterialSymbols

/** 设置项条目的默认最小行高。 */
internal val SettingsItemHeight = LedgerStyle.dimensions.rowMinHeight

/**
 * 设置页面中的通用操作行组件。
 *
 * 包装在卡片底板中，支持展示主标题、副标题、外链标识图标以及右侧导航箭头，
 * 并支持启用/禁用状态控制。
 *
 * @param title 操作行主标题
 * @param onClick 点击事件回调
 * @param modifier 修饰符
 * @param subtitle 可选的副标题说明文字
 * @param contentColor 标题文字颜色
 * @param externalLink 是否指向外部链接；若为 true 则在标题右侧显示外链图标并隐藏尾部导航箭头
 * @param showChevron 是否在右侧显示导航箭头（在 [externalLink] 为 false 时生效）
 * @param enabled 是否允许交互
 */
@Composable
internal fun SettingsActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    externalLink: Boolean = false,
    showChevron: Boolean = true,
    enabled: Boolean = true,
) {
    CardBase(modifier, contentPadding = PaddingValues(LedgerStyle.spacing.none), contentSpacing = LedgerStyle.spacing.none) {
        ListRowBase(
            headline = {
                Row(horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.hairline), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.bodyLarge,
                        color = contentColor.copy(alpha = contentColor.alpha * if (enabled) 1f else LedgerStyle.opacity.disabled))
                    if (externalLink) Icon(MaterialSymbols.NorthEast, null, Modifier.size(LedgerStyle.icons.externalLink),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            modifier = Modifier.heightIn(min = if (subtitle == null) SettingsItemHeight else LedgerStyle.dimensions.supportingRowMinHeight)
                .semantics { if (!enabled) disabled() },
            supportingText = if (subtitle == null) null else ({
                Text(subtitle)
            }),
            supportingSpacing = LedgerStyle.spacing.tiny,
            trailing = if (!showChevron || externalLink) null else ({
                Icon(MaterialSymbols.ChevronRight, null, Modifier.size(LedgerStyle.icons.inline), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }),
            onClick = if (enabled) onClick else null,
        )
    }
}
