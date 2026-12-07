package cn.turingzy.ledger.ui.feature.settings.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import cn.turingzy.ledger.R
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.ListRowBase
import cn.turingzy.ledger.ui.component.base.ListRowDividerBase
import cn.turingzy.ledger.ui.feature.settings.SettingsGroup
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 设置页的排序行统一使用左侧手柄，放手后提交时才改变持久化顺序。 */
@Composable
internal fun <T : Any> SettingsReorderGroup(
    items: List<T>,
    title: (T) -> String,
    onReorder: (List<T>) -> Unit,
    saveFailed: Boolean,
    scrollState: ScrollState,
    viewportTop: Float,
    trailing: (@Composable (T) -> Unit)? = null,
) {
    var order by remember(items, saveFailed) { mutableStateOf(items) }
    val rowHeights = remember { mutableStateMapOf<T, Int>() }
    var groupTop by remember { mutableFloatStateOf(0f) }
    var drag by remember(order) { mutableStateOf<SettingsRowDrag<T>?>(null) }
    val density = LocalDensity.current
    val edge = with(density) { 40.dp.toPx() }
    val headerHeight = with(density) { SettingsPageHeaderHeight.toPx() }
    val currentScroll = scrollState.value
    val activeDrag = drag
    val direction = if (activeDrag == null) 0 else {
        val pointerY = activeDrag.startY + activeDrag.distance
        when {
            pointerY < headerHeight + edge -> -1
            pointerY > scrollState.viewportSize - edge -> 1
            else -> 0
        }
    }
    LaunchedEffect(scrollState, direction) {
        if (direction == 0) return@LaunchedEffect
        val step = with(density) { 8.dp.toPx() } * direction
        while (true) {
            withFrameNanos { }
            if (scrollState.scrollBy(step) == 0f) break
        }
    }
    val positions = order.rowPositions(rowHeights)
    val previewOrder = activeDrag?.reorder(order, rowHeights, currentScroll) ?: order
    val previewPositions = previewOrder.rowPositions(rowHeights)
    val finishDrag by rememberUpdatedState {
        val reordered = drag?.reorder(order, rowHeights, scrollState.value)
        drag = null
        if (reordered != null && reordered != order) {
            order = reordered
            onReorder(reordered)
        }
    }
    val startDrag by rememberUpdatedState<(T) -> Unit> { item ->
        if (order.all(rowHeights::containsKey)) {
            val center = positions.getValue(item) + rowHeights.getValue(item) / 2f
            drag = SettingsRowDrag(item, groupTop + center - viewportTop, scrollState.value)
        }
    }
    // 扩大拖动区域，同时保持图标与其他设置行对齐。
    val handleOverhang = (LedgerStyle.dimensions.touchTarget - LedgerStyle.dimensions.listIconContainer) / 2
    SettingsGroup(Modifier.onGloballyPositioned { groupTop = it.positionInRoot().y }) {
        order.forEachIndexed { index, item ->
            key(item) {
                val label = title(item)
                val isDragging = activeDrag?.item == item
                val top = positions.getValue(item)
                val offset = if (isDragging) {
                    val bottomSpace = order.sumOf(rowHeights::getValue) - top - rowHeights.getValue(item)
                    activeDrag.offset(currentScroll).coerceIn(-top.toFloat(), bottomSpace.toFloat())
                } else {
                    (previewPositions.getValue(item) - top).toFloat()
                }
                Box(
                    Modifier.zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer { translationY = offset }
                        .background(LedgerStyle.colors.surface)
                        .onSizeChanged { rowHeights[item] = it.height },
                ) {
                    ListRowBase(
                        headline = { Text(label, style = LedgerStyle.typography.settingsRowTitle) },
                        contentPadding = PaddingValues(
                            start = LedgerStyle.spacing.rowHorizontal - handleOverhang,
                            end = LedgerStyle.spacing.rowHorizontal,
                        ),
                        trailing = trailing?.let { content -> { content(item) } },
                        leadingSpacing = LedgerStyle.spacing.settingsIconGap - handleOverhang,
                        leading = {
                            val reorderLabel = stringResource(R.string.settings_reorder_item, label)
                            val moveUp = stringResource(R.string.settings_move_item_up)
                            val moveDown = stringResource(R.string.settings_move_item_down)
                            Box(
                                Modifier.size(LedgerStyle.dimensions.touchTarget).semantics {
                                    contentDescription = reorderLabel
                                    customActions = buildList {
                                        if (index > 0) add(CustomAccessibilityAction(moveUp) {
                                            onReorder(order.moving(item, index - 1))
                                            true
                                        })
                                        if (index < order.lastIndex) add(CustomAccessibilityAction(moveDown) {
                                            onReorder(order.moving(item, index + 1))
                                            true
                                        })
                                    }
                                }.pointerInput(order, item) {
                                    detectVerticalDragGestures(
                                        onDragStart = { startDrag(item) },
                                        onDragCancel = { drag = null },
                                        onDragEnd = { finishDrag() },
                                    ) { change, delta ->
                                        change.consume()
                                        drag = drag?.let { it.copy(distance = it.distance + delta) }
                                    }
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    MaterialSymbols.Reorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(LedgerStyle.icons.default),
                                )
                            }
                        },
                    )
                    if (item != previewOrder.last()) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
                            ListRowDividerBase(startInset = LedgerStyle.dimensions.settingsDividerInset)
                        }
                    }
                }
            }
        }
    }
}

/** 记录起始位置，自动滚动时让拖动行继续跟手。 */
private data class SettingsRowDrag<T>(
    val item: T,
    val startY: Float,
    val startScroll: Int,
    val distance: Float = 0f,
) {
    /** 将手指移动和列表滚动合并为相对原始行的位移。 */
    fun offset(scroll: Int): Float = distance + (scroll - startScroll)

    /** 拖过相邻行的中心后，该行移到拖动项的另一侧。 */
    fun reorder(order: List<T>, heights: Map<T, Int>, scroll: Int): List<T> {
        val positions = order.rowPositions(heights)
        val center = positions.getValue(item) + heights.getValue(item) / 2f + offset(scroll)
        val index = order.count { other ->
            other != item && center > positions.getValue(other) + heights.getValue(other) / 2f
        }
        return order.moving(item, index)
    }
}

/** 计算各行在当前排列下的顶部位置，兼容不同字号导致的行高差异。 */
private fun <T> List<T>.rowPositions(heights: Map<T, Int>): Map<T, Int> {
    var top = 0
    return associateWith { item ->
        val position = top
        top += heights[item] ?: 0
        position
    }
}

/** 将指定项移动到目标索引，其余项保持相对顺序。 */
private fun <T> List<T>.moving(item: T, index: Int): List<T> = toMutableList().apply {
    remove(item)
    add(index, item)
}
