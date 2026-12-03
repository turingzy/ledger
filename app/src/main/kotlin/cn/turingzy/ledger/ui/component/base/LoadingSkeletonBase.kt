package cn.turingzy.ledger.ui.component.base

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalInspectionMode
import cn.turingzy.ledger.ui.theme.LedgerStyle
import kotlinx.coroutines.delay

/** 等待超过 300 毫秒再显示占位，数据就绪时立即替换为真实内容。 */
@Composable
internal fun rememberShowLoadingSkeleton(loading: Boolean): Boolean {
    if (LocalInspectionMode.current) return loading
    var visible by remember(loading) { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading) {
            delay(300)
            visible = true
        }
    }
    return visible
}

/** 按页面提供的尺寸绘制骨架，随当前主题调整颜色。 */
@Composable
internal fun LoadingSkeletonBlock(modifier: Modifier, shape: Shape = LedgerStyle.shapes.pill) {
    Box(modifier.background(LedgerStyle.colors.textSecondary.copy(alpha = 0.16f), shape))
}
