package cn.turingzy.ledger.ui.component.base

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import cn.turingzy.ledger.R
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle

private val DropdownSearchFieldHeight = 32.dp

/**
 * 表单字段外框容器。
 *
 * 提供浮动标签、状态边框及底部错误文案展示。
 *
 * @param label 浮动显示在上边框的标签文本。
 * @param modifier 应用于整个表单字段容器的修饰符。
 * @param focused 是否处于聚焦状态。
 * @param enabled 字段是否可用。
 * @param error 错误提示文本，为 null 时不显示。
 * @param isError 是否使用错误色。跨字段校验可在组下显示统一提示。
 * @param onClick 可选的点击事件回调，传入时使整个外框可点击。
 * @param underlined 是否以独立标签与底部细线展示。
 * @param content 字段内部行内容插槽。
 */
@Composable
fun FormFieldFrameBase(
    label: String,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    enabled: Boolean = true,
    error: String? = null,
    isError: Boolean = error != null,
    onClick: (() -> Unit)? = null,
    underlined: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val labelBackground = LocalSurfaceBackground.current.takeOrElse { colors.surface }
    val highlight = when {
        !enabled -> null
        isError -> colors.error
        focused -> colors.primary
        else -> null
    }
    val borderColor = if (enabled) highlight ?: colors.outlineVariant
        else colors.onSurface.copy(alpha = LedgerStyle.opacity.disabledFieldBorder)
    val labelColor = if (enabled) highlight ?: colors.onSurfaceVariant
        else colors.onSurface.copy(alpha = LedgerStyle.opacity.disabled)
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = onClick != null) {
        if (!enabled) disabled()
        if (error != null && enabled) this.error(error)
    }) {
        if (underlined) {
            Text(label, style = LedgerStyle.typography.cardTitle, color = labelColor)
            val valueModifier = Modifier.fillMaxWidth().heightIn(min = LedgerStyle.dimensions.compactIconButton)
            Row(
                modifier = if (onClick == null) valueModifier else valueModifier.clip(LedgerStyle.shapes.control)
                    .uiClickable(enabled = enabled, showPressFeedback = false, onClick = onClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
                content = content,
            )
            DividerBase()
        } else {
            Box(Modifier.fillMaxWidth().padding(top = LedgerStyle.dimensions.fieldLabelOffset)) {
                Row(
                    Modifier.fillMaxWidth().height(LedgerStyle.dimensions.rowMinHeight)
                        .clip(LedgerStyle.shapes.field)
                        .border(LedgerStyle.dimensions.formBorderThickness, borderColor, LedgerStyle.shapes.field)
                        .then(if (onClick == null) Modifier else Modifier.clickable(
                            enabled = enabled, interactionSource = remember { MutableInteractionSource() },
                            indication = null, onClick = onClick,
                        ))
                        .padding(horizontal = LedgerStyle.spacing.large),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
                    content = content,
                )
                Text(
                    label,
                    Modifier.align(Alignment.TopStart).offset(x = LedgerStyle.spacing.large, y = -LedgerStyle.dimensions.fieldLabelOffset)
                        .background(labelBackground).padding(horizontal = LedgerStyle.spacing.extraSmall),
                    style = MaterialTheme.typography.bodyMedium,
                    color = labelColor,
                )
            }
        }
        if (error != null && enabled) {
            Text(error, Modifier.padding(start = LedgerStyle.spacing.large, top = LedgerStyle.spacing.extraSmall), style = MaterialTheme.typography.labelSmall, color = colors.error)
        }
    }
}

/**
 * 基础下拉菜单组件。
 *
 * 在独立弹窗 ([Popup]) 中以列表形式展示选项，支持自定义定位、选中状态勾选标识以及自动滚动至初始选中项。
 *
 * @param T 选项数据类型。
 * @param options 待展示的选项列表。
 * @param optionLabel 获取选项显示文本的转换函数。
 * @param isSelected 判断某选项是否处于选中状态的判断函数。
 * @param onSelect 点击选中某个选项时的回调。
 * @param onDismissRequest 请求关闭下拉菜单时的回调。
 * @param positionProvider 决定弹窗相对锚点显示位置的 [PopupPositionProvider]。
 * @param modifier 应用于内部滚动列表的修饰符。
 * @param maxHeight 下拉菜单的最大允许高度。
 * @param menuWidth 弹出菜单的宽度。
 * @param optionTextColor 选项文字颜色。
 * @param centerSelectedOptionOnOpen 展开时尽量将已选项放在可视区域中央。
 * @param optionIcon 为每个选项提供图标，返回 null 时不占用图标的空间。
 * @param searchPlaceholder 非空时显示搜索框，按选项显示文本筛选。
 */
@Composable
fun <T> DropdownMenuBase(
    options: List<T>,
    optionLabel: (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    onDismissRequest: () -> Unit,
    positionProvider: PopupPositionProvider,
    modifier: Modifier = Modifier,
    maxHeight: Dp = LedgerStyle.dimensions.dropdownMaxHeight,
    optionTextColor: Color = LedgerStyle.colors.textPrimary,
    menuWidth: Dp = LedgerStyle.dimensions.dropdownWidth,
    centerSelectedOptionOnOpen: Boolean = false,
    optionIcon: (T) -> (@Composable () -> Unit)? = { null },
    searchPlaceholder: String? = null,
) {
    val dimensions = LedgerStyle.dimensions
    val colors = LedgerStyle.colors
    val itemHeight = dimensions.dropdownItemHeight
    val padding = LedgerStyle.spacing.extraSmall
    val searchHeight = if (searchPlaceholder == null) LedgerStyle.spacing.none else DropdownSearchFieldHeight + padding * 2
    val menuHeight = minOf(maxHeight, searchHeight + itemHeight * options.size + padding * 2)
    var query by remember { mutableStateOf("") }
    val searchTerm = query.trim()
    val visibleOptions = remember(options, optionLabel, searchTerm) {
        if (searchTerm.isEmpty()) options else options.filter { optionLabel(it).contains(searchTerm, ignoreCase = true) }
    }
    val selectedIndex = options.indexOfFirst(isSelected)
    val (initialIndex, initialOffset) = if (centerSelectedOptionOnOpen && selectedIndex >= 0) with(LocalDensity.current) {
        val itemPx = itemHeight.roundToPx()
        val paddingPx = padding.roundToPx()
        val viewportPx = (menuHeight.roundToPx() - searchHeight.roundToPx()).coerceAtLeast(0)
        val maxScroll = (itemPx * options.size + paddingPx * 2 - viewportPx).coerceAtLeast(0)
        val scroll = (selectedIndex * itemPx + paddingPx - (viewportPx - itemPx) / 2).coerceIn(0, maxScroll)
        scroll / itemPx to scroll % itemPx
    } else selectedIndex.coerceAtLeast(0) to 0
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        SurfaceBase(
            Modifier.width(menuWidth).height(menuHeight),
            shape = LedgerStyle.shapes.card, color = colors.overlay, contentColor = colors.textPrimary,
            tonalElevation = LedgerStyle.spacing.none, shadowElevation = dimensions.dropdownShadow,
            border = BorderStroke(dimensions.dropdownBorder, colors.outline),
        ) {
            Column {
                if (searchPlaceholder != null) {
                    DropdownSearchFieldBase(query, { query = it }, searchPlaceholder)
                }
                key(searchTerm) {
                    val listState = if (searchTerm.isEmpty()) rememberLazyListState(initialIndex, initialOffset)
                    else rememberLazyListState()
                    LazyColumn(
                        modifier = modifier.fillMaxWidth().weight(1f),
                        state = listState,
                        contentPadding = PaddingValues(vertical = padding),
                    ) {
                        if (searchTerm.isNotEmpty() && visibleOptions.isEmpty()) item {
                            Text(
                                stringResource(R.string.ui_no_matching_options),
                                Modifier.padding(horizontal = LedgerStyle.spacing.large, vertical = LedgerStyle.spacing.medium),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        itemsIndexed(visibleOptions, key = { index, _ -> index }) { _, option ->
                            DropdownMenuItem(
                                modifier = Modifier.height(itemHeight),
                                contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.large),
                                text = {
                                    Text(optionLabel(option), style = MaterialTheme.typography.bodyMedium,
                                        color = optionTextColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                leadingIcon = optionIcon(option),
                                trailingIcon = if (isSelected(option)) ({
                                    Icon(MaterialSymbols.Check, null, Modifier.size(LedgerStyle.icons.inline), tint = colors.info)
                                }) else null,
                                onClick = { onSelect(option) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 菜单顶部使用与账本搜索一致的胶囊样式，点击输入时唤起键盘。 */
@Composable
private fun DropdownSearchFieldBase(query: String, onQueryChange: (String) -> Unit, placeholder: String) {
    val colors = LedgerStyle.colors
    val spacing = LedgerStyle.spacing
    val textStyle = LedgerStyle.typography.searchInput
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().padding(spacing.extraSmall)
            .semantics { contentDescription = placeholder },
        singleLine = true,
        textStyle = textStyle.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.textPrimary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().height(DropdownSearchFieldHeight)
                    .clip(LedgerStyle.shapes.pill).background(colors.fieldBackground)
                    .padding(start = spacing.large, end = spacing.extraSmall),
                horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(MaterialSymbols.Search, null, Modifier.size(LedgerStyle.icons.default), tint = colors.textSecondary)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(placeholder, style = textStyle, color = colors.textSupporting,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    input()
                }
                if (query.isNotEmpty()) IconButtonBase(
                    MaterialSymbols.Close, stringResource(R.string.ui_clear_search), { onQueryChange("") },
                    modifier = Modifier.size(DropdownSearchFieldHeight),
                )
            }
        },
    )
}

/**
 * 下拉展开状态指示图标。
 *
 * 折叠时显示向右箭头，展开时显示下拉箭头（并根据是否向上弹出进行旋转指示），并附带无障碍语义状态描述。
 *
 * @param expanded 是否处于展开状态。
 * @param modifier 应用于指示图标的修饰符。
 * @param opensUp 菜单展开时是否朝上方弹出（朝上弹出时箭头翻转 180 度）。
 * @param contentColor 图标颜色。
 */
@Composable
fun DropdownIndicatorBase(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    opensUp: Boolean = true,
    contentColor: Color = LedgerStyle.colors.textSecondary,
) {
    val state = stringResource(if (expanded) R.string.ui_expanded else R.string.ui_collapsed)
    Icon(
        if (expanded) MaterialSymbols.ExpandMore else MaterialSymbols.ChevronRight,
        contentDescription = null,
        modifier = modifier.size(LedgerStyle.icons.inline).rotate(if (expanded && opensUp) 180f else 0f)
            .semantics { stateDescription = state },
        tint = contentColor,
    )
}
