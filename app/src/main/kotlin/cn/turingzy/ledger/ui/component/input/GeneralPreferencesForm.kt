package cn.turingzy.ledger.ui.component.input

import cn.turingzy.ledger.ui.component.base.DropdownIndicatorBase
import androidx.compose.foundation.layout.*
import cn.turingzy.ledger.ui.component.base.CardBase
import cn.turingzy.ledger.ui.component.base.ListRowDividerBase
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.ui.component.MaterialSymbols

/**
 * 通用偏好设置表单卡片。
 *
 * 共用语言和主题选择，调用方提供本组的最后一行。
 *
 * @param value 当前偏好设置配置 [AppPreferences]。
 * @param onChange 偏好设置变更时的回调。
 * @param enabled 是否允许用户交互，默认为 true。
 * @param lastRow 追加的设置行，如首次设置的汇总币种或外观的收支配色。
 */
@Composable
internal fun GeneralPreferencesForm(
    value: AppPreferences,
    onChange: (AppPreferences) -> Unit,
    enabled: Boolean = true,
    lastRow: @Composable () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val language = when (value.language) {
        "zh", "en" -> value.language
        else -> if (locale.language == "en") "en" else "zh"
    }
    CardBase(
        contentPadding = PaddingValues(LedgerStyle.spacing.none),
        contentSpacing = LedgerStyle.spacing.none,
    ) {
        PreferenceChoice(
            title = stringResource(R.string.preference_language),
            selected = language,
            options = listOf("zh" to "简体中文", "en" to "English"),
            enabled = enabled,
            horizontalPadding = LedgerStyle.spacing.rowHorizontal,
            onSelect = { onChange(value.copy(language = it)) },
        )
        ListRowDividerBase()
        PreferenceChoice(
            title = stringResource(R.string.preference_theme),
            selected = value.theme,
            options = listOf(
                "system" to stringResource(R.string.follow_system),
                "light" to stringResource(R.string.light_theme),
                "dark" to stringResource(R.string.dark_theme),
            ),
            enabled = enabled,
            horizontalPadding = LedgerStyle.spacing.rowHorizontal,
            onSelect = { onChange(value.copy(theme = it)) },
        )
        ListRowDividerBase()
        lastRow()
    }
}

/** 设置页通过小锁标明汇总币种为只读。 */
@Composable
internal fun LockedReportingCurrency(currency: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = LedgerStyle.dimensions.rowMinHeight)
            .padding(horizontal = LedgerStyle.spacing.rowHorizontal)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.small),
    ) {
        Text(stringResource(R.string.display_currency), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(currency, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            imageVector = MaterialSymbols.Lock,
            contentDescription = stringResource(R.string.reporting_currency_locked),
            modifier = Modifier.size(LedgerStyle.icons.small),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 偏好设置单项选择行组件。
 *
 * 点击后以向下弹出的下拉菜单（[LedgerDropdown]）形式展示候选选项。
 *
 * @param title 设置项标题。
 * @param selected 当前选中项的 key。
 * @param options 待选选项列表，每个元素为 (key, 显示文本) 二元组。
 * @param enabled 是否允许交互。
 * @param selectedLabel 收起时的显示值，默认沿用菜单里的选项文案。
 * @param selectedText 收起时可选的带样式文字。
 * @param optionText 展开时可选的带样式文字。
 * @param menuWidth 弹出菜单的宽度。
 * @param horizontalPadding 行内容左右内边距。
 * @param centerSelectedOptionOnOpen 展开时尽量将已选项放在可视区域中央。
 * @param optionIcon 为每个选项提供图标，返回 null 时不占用图标的空间。
 * @param searchPlaceholder 非空时在菜单中显示搜索框。
 * @param titleAccessory 标题旁的可选控件。
 * @param onSelect 选中某个选项 key 时的回调。
 */
@Composable
internal fun PreferenceChoice(
    title: String,
    selected: String,
    options: List<Pair<String, String>>,
    enabled: Boolean = true,
    selectedLabel: String = options.firstOrNull { it.first == selected }?.second ?: selected,
    menuWidth: Dp = LedgerStyle.dimensions.dropdownWidth,
    horizontalPadding: Dp = LedgerStyle.spacing.large,
    centerSelectedOptionOnOpen: Boolean = false,
    titleAccessory: (@Composable () -> Unit)? = null,
    optionIcon: (Pair<String, String>) -> (@Composable () -> Unit)? = { null },
    searchPlaceholder: String? = null,
    selectedText: AnnotatedString? = null,
    optionText: ((Pair<String, String>) -> AnnotatedString)? = null,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LedgerDropdown(
        options = options,
        optionLabel = { it.second },
        isSelected = { it.first == selected },
        onSelect = { if (enabled) onSelect(it.first) },
        direction = DropdownDirection.DOWN,
        menuWidth = menuWidth,
        centerSelectedOptionOnOpen = centerSelectedOptionOnOpen,
        optionIcon = optionIcon,
        searchPlaceholder = searchPlaceholder,
        optionText = optionText,
    ) { anchorModifier, expanded, opensUp, onToggle ->
        Box(
            Modifier.fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = title }
                .uiClickable(enabled = enabled, showPressFeedback = false, onClick = onToggle)
                .padding(horizontal = horizontalPadding),
        ) {
            Row(
                anchorModifier.fillMaxWidth().heightIn(min = LedgerStyle.dimensions.rowMinHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.inlineGap),
            ) {
                val titleColor = colors.onSurface.copy(alpha = if (enabled) 1f else LedgerStyle.opacity.disabled)
                if (titleAccessory == null) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = titleColor)
                } else {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge, color = titleColor)
                        titleAccessory()
                    }
                }
                Text(selectedText ?: AnnotatedString(selectedLabel),
                    color = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else LedgerStyle.opacity.disabled),
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.End,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                DropdownIndicatorBase(expanded, opensUp = opensUp, contentColor = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else LedgerStyle.opacity.disabled))
            }
        }
    }
}
