package cn.turingzy.ledger.ui.component.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import cn.turingzy.ledger.R
import cn.turingzy.ledger.navigation.TopLevelDestination
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.IconButtonContentBase
import cn.turingzy.ledger.ui.interaction.UiInteractionKind
import cn.turingzy.ledger.ui.interaction.rememberSystemClickFeedback
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.theme.LedgerTheme
import kotlin.math.abs

/** 记录横排导航或菜单所在的物理侧，位置始终对应滑动方向。 */
internal enum class BottomNavigationLayout(val position: Float) {
    Tabs(0f),
    MenuLeft(-1f),
    MenuRight(1f),
}

/** 将顶级导航与记账入口放在同一底部区域，菜单列表以按钮所在侧为锚点。 */
@Composable
internal fun LedgerBottomBar(
    layout: BottomNavigationLayout,
    onLayoutChange: (BottomNavigationLayout) -> Unit,
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    onRecord: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    val showTabs = layout == BottomNavigationLayout.Tabs
    val menuOnLeft = layout == BottomNavigationLayout.MenuLeft
    val menuAlignment = if (menuOnLeft) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight
    val colors = MaterialTheme.colorScheme
    val clickFeedback = rememberSystemClickFeedback()
    var menuExpanded by remember(layout, visible) { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(layout.position) }
    var dragging by remember { mutableStateOf(false) }
    var dragEndCount by remember { mutableIntStateOf(0) }
    val navigationReady by remember(layout, visible) {
        derivedStateOf { visible && !dragging && position == layout.position }
    }
    val showMenuIcon by remember { derivedStateOf { abs(position) > 0.55f } }
    val latestOnLayoutChange by rememberUpdatedState(onLayoutChange)
    val visibility = animateFloatAsState(if (visible) 1f else 0f, tween(160), label = "BottomBarVisibility")

    // 手指控制实时位置，松手后同一块底板继续滑到目标或返回。
    LaunchedEffect(layout, visible, dragging, dragEndCount) {
        if (!visible) {
            dragging = false
            position = layout.position
        } else if (!dragging && position != layout.position) {
            animate(position, layout.position, animationSpec = tween(220)) { value, _ ->
                position = value
            }
        }
    }
    val swipe = if (visible) Modifier.pointerInput(layout) {
        var startPosition = 0f
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = {
                startPosition = position
                distance = 0f
                dragging = true
                menuExpanded = false
            },
            onHorizontalDrag = { _, delta ->
                distance += delta
                val nextPosition = startPosition + distance / 112.dp.toPx()
                position = when (layout) {
                    BottomNavigationLayout.Tabs -> nextPosition.coerceIn(-1f, 1f)
                    BottomNavigationLayout.MenuLeft -> nextPosition.coerceIn(-1f, 0f)
                    BottomNavigationLayout.MenuRight -> nextPosition.coerceIn(0f, 1f)
                }
            },
            onDragEnd = {
                val threshold = 24.dp.toPx()
                when {
                    showTabs && distance <= -threshold -> latestOnLayoutChange(BottomNavigationLayout.MenuLeft)
                    showTabs && distance >= threshold -> latestOnLayoutChange(BottomNavigationLayout.MenuRight)
                    menuOnLeft && distance >= threshold -> latestOnLayoutChange(BottomNavigationLayout.Tabs)
                    layout == BottomNavigationLayout.MenuRight && distance <= -threshold ->
                        latestOnLayoutChange(BottomNavigationLayout.Tabs)
                }
                dragging = false
                dragEndCount++
            },
            onDragCancel = {
                dragging = false
                dragEndCount++
            },
        )
    } else Modifier

    BackHandler(enabled = menuExpanded) { menuExpanded = false }
    val recordAlignment = remember {
        Alignment { size, space, _ ->
            IntOffset(lerp(0, space.width - size.width, (1f - position) / 2f), space.height - size.height)
        }
    }

    Box(modifier) {
        if (menuExpanded) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                detectTapGestures { menuExpanded = false }
            })
        }
        Box(
            Modifier.matchParentSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = BottomBarVerticalPadding),
        ) {
            LedgerFloatingActionButton(
                visible = visible,
                onClick = {
                    menuExpanded = false
                    onRecord()
                },
                modifier = Modifier.align(recordAlignment).offset {
                    val stacked = (BottomBarHeight + BottomBarVerticalPadding).roundToPx()
                    val alongside = ((BottomBarHeight - LedgerStyle.dimensions.touchTarget) / 2).roundToPx()
                    // 先向侧面让出胶囊，再落到同一行。
                    val descent = ((abs(position) - 0.6f) / 0.4f).coerceIn(0f, 1f)
                    IntOffset(0, -lerp(stacked, alongside, descent))
                },
            )

            Box(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(BottomBarHeight)
                    .navigationPillPosition { position }
                    .graphicsLayer { alpha = visibility.value }
                    .shadow(LedgerStyle.dimensions.floatingBarShadow, CircleShape)
                    .background(LedgerStyle.colors.surface)
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = colors.outlineVariant.alpha * 0.5f), CircleShape)
                    .then(swipe),
                contentAlignment = Alignment.Center,
            ) {
                val moveLeft = stringResource(R.string.ui_move_navigation_menu_left)
                val moveRight = stringResource(R.string.ui_move_navigation_menu_right)
                val tabsEnabled = navigationReady && showTabs
                BottomNavigationTabs(
                    destinations = destinations,
                    currentDestination = currentDestination,
                    onNavigateToDestination = onNavigateToDestination,
                    enabled = tabsEnabled,
                    modifier = Modifier.graphicsLayer { alpha = (1f - abs(position) / 0.4f).coerceIn(0f, 1f) }
                        .then(if (tabsEnabled) Modifier.semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(moveLeft) {
                                    onLayoutChange(BottomNavigationLayout.MenuLeft)
                                    true
                                },
                                CustomAccessibilityAction(moveRight) {
                                    onLayoutChange(BottomNavigationLayout.MenuRight)
                                    true
                                },
                            )
                        } else Modifier.clearAndSetSemantics { hideFromAccessibility() }),
                )
                if (showMenuIcon) {
                    val showTabsLabel = stringResource(R.string.ui_show_navigation_tabs)
                    val menuEnabled = navigationReady && !showTabs
                    IconButtonContentBase(
                        onClick = {
                            clickFeedback()
                            menuExpanded = !menuExpanded
                        },
                        enabled = menuEnabled,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = LedgerStyle.colors.textPrimary,
                            disabledContentColor = LedgerStyle.colors.textPrimary,
                        ),
                        interaction = UiInteractionKind.Navigation,
                        modifier = Modifier.fillMaxWidth().height(BottomBarHeight)
                            .graphicsLayer { alpha = ((abs(position) - 0.55f) / 0.45f).coerceIn(0f, 1f) }
                            .then(if (menuEnabled) Modifier.semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction(showTabsLabel) {
                                        onLayoutChange(BottomNavigationLayout.Tabs)
                                        true
                                    },
                                )
                            } else Modifier.clearAndSetSemantics { hideFromAccessibility() }),
                    ) {
                        Icon(
                            imageVector = if (menuExpanded) MaterialSymbols.Close else MaterialSymbols.Menu,
                            contentDescription = stringResource(
                                if (menuExpanded) R.string.ui_close_navigation_menu else R.string.ui_open_navigation_menu,
                            ),
                            modifier = Modifier.size(BottomControlIconSize),
                        )
                    }
                }
            }
            if (!showTabs) {
                val menuTransition = updateTransition(menuExpanded, label = "BottomNavigationMenu")
                val shadowElevation = menuTransition.animateDp(
                    transitionSpec = { tween(MenuMotionMillis) },
                    label = "MenuShadow",
                ) { expanded -> if (expanded) LedgerStyle.dimensions.dropdownShadow else 0.dp }
                menuTransition.AnimatedVisibility(
                    visible = { it },
                    enter = expandVertically(tween(MenuMotionMillis), expandFrom = Alignment.Bottom),
                    exit = shrinkVertically(tween(MenuMotionMillis), shrinkTowards = Alignment.Bottom),
                    modifier = Modifier.align(menuAlignment)
                        .padding(bottom = BottomBarHeight + 4.dp)
                        .navigationMenuSurface { shadowElevation.value },
                ) {
                    BottomNavigationMenu(
                        destinations = destinations,
                        currentDestination = currentDestination,
                        menuOnLeft = menuOnLeft,
                        enabled = menuExpanded,
                        onNavigateToDestination = { destination ->
                            menuExpanded = false
                            onNavigateToDestination(destination)
                        },
                    )
                }
            }
        }
    }
}

private const val MenuMotionMillis = 200

/** 让胶囊底板保持等高，宽度变动时固定在滑动所指向的物理侧。 */
private fun Modifier.navigationPillPosition(position: () -> Float): Modifier = layout { measurable, constraints ->
    val progress = position()
    val availableWidth = constraints.maxWidth
    val compactWidth = 64.dp.roundToPx().coerceAtMost(availableWidth)
    val width = lerp(availableWidth, compactWidth, abs(progress))
    val pill = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(availableWidth, pill.height) {
        pill.place(if (progress <= 0f) 0 else availableWidth - pill.width, 0)
    }
}

/** 保留横排导航的图标、选中样式及切换反馈。 */
@Composable
private fun BottomNavigationTabs(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val clickFeedback = rememberSystemClickFeedback()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .selectableGroup()
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinations.forEach { destination ->
            val selected = destination == currentDestination
            val interactionSource = remember(destination) { MutableInteractionSource() }
            val iconTint by animateColorAsState(
                targetValue = if (selected) colors.primary.copy(alpha = 0.82f) else colors.onSurface,
                animationSpec = tween(durationMillis = 120),
                label = "TabIconTint",
            )

            val selectionColor by animateColorAsState(
                targetValue = if (selected) colors.primary.copy(alpha = 0.065f) else Color.Transparent,
                animationSpec = tween(durationMillis = 120),
                label = "TabSelectionColor",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(selectionColor)
                    .navigationPressFeedback(interactionSource, enabled = enabled)
                    .then(if (!enabled) Modifier else Modifier.selectable(
                        selected = selected,
                        role = Role.Tab,
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        if (!selected) {
                            clickFeedback()
                            onNavigateToDestination(destination)
                        }
                    }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.tiny, Alignment.CenterVertically),
            ) {
                Icon(
                    imageVector = if (selected) destination.selectedIcon else destination.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(LedgerStyle.icons.navigation),
                )
                Text(
                    text = stringResource(destination.labelResource),
                    fontSize = LedgerStyle.typography.caption.fontSize,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = iconTint,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 将图标放在靠近菜单按钮的一侧，小窗口中可滚动完整菜单。 */
@Composable
private fun BottomNavigationMenu(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    menuOnLeft: Boolean,
    enabled: Boolean,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val clickFeedback = rememberSystemClickFeedback()
    val iconFirst = menuOnLeft == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    Column(
        modifier = Modifier.width(144.dp)
            .then(if (enabled) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() })
            .selectableGroup()
            .verticalScroll(rememberScrollState(), enabled = enabled)
            .padding(4.dp),
    ) {
        destinations.forEach { destination ->
            val selected = destination == currentDestination
            val tint = if (selected) colors.primary.copy(alpha = 0.82f) else colors.onSurface
            val interactionSource = remember(destination) { MutableInteractionSource() }
            val icon: @Composable () -> Unit = {
                Icon(
                    imageVector = if (selected) destination.selectedIcon else destination.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(if (!enabled) Modifier else Modifier.selectable(
                        selected = selected,
                        role = Role.Tab,
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        clickFeedback()
                        onNavigateToDestination(destination)
                    })
                    .padding(vertical = 2.dp)
                    .clip(LedgerStyle.shapes.card)
                    .background(if (selected) colors.primary.copy(alpha = 0.065f) else Color.Transparent)
                    .navigationPressFeedback(interactionSource, enabled = enabled)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (iconFirst) icon()
                Text(
                    text = stringResource(destination.labelResource),
                    modifier = Modifier.weight(1f),
                    color = tint,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = if (menuOnLeft) TextAlign.Left else TextAlign.Right,
                )
                if (!iconFirst) icon()
            }
        }
    }
}

/** 投影位于伸缩裁剪外侧，与面板共用圆角和过渡。 */
@Composable
private fun Modifier.navigationMenuSurface(elevation: () -> Dp): Modifier {
    val panelShape = LedgerStyle.shapes.card
    val colors = MaterialTheme.colorScheme
    return graphicsLayer {
        shape = panelShape
        clip = true
        shadowElevation = elevation().toPx()
    }
        .border(0.5.dp, colors.outlineVariant.copy(alpha = colors.outlineVariant.alpha * 0.5f), panelShape)
        .background(LedgerStyle.colors.surface)
}

@Preview(name = "Ledger Selected", showBackground = true, backgroundColor = 0xFFF2F2F7)
@Composable
private fun LedgerBottomBarLedgerPreview() {
    LedgerTheme {
        Box(Modifier.fillMaxWidth().height(160.dp)) {
            LedgerBottomBar(
                layout = BottomNavigationLayout.Tabs,
                onLayoutChange = {},
                destinations = TopLevelDestination.entries,
                currentDestination = TopLevelDestination.BILL,
                onNavigateToDestination = {},
                onRecord = {},
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Preview(name = "Right Navigation Menu", showBackground = true, backgroundColor = 0xFFF2F2F7)
@Composable
private fun LedgerBottomBarMenuPreview() {
    LedgerTheme {
        Box(Modifier.navigationMenuSurface { LedgerStyle.dimensions.dropdownShadow }) {
            BottomNavigationMenu(
                destinations = TopLevelDestination.entries,
                currentDestination = TopLevelDestination.ANALYTICS,
                menuOnLeft = false,
                enabled = true,
                onNavigateToDestination = {},
            )
        }
    }
}
