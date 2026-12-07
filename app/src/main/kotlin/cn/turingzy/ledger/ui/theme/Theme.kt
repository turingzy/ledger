package cn.turingzy.ledger.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import cn.turingzy.ledger.ui.LocalGeneralOptions
import cn.turingzy.ledger.ui.interaction.rememberUiIndication

/**
 * 应用深色模式 Material 3 配色方案。
 */
private val DarkColorScheme = darkColorScheme(
    tertiary = Green500,
    primary = Blue400,
    onPrimary = Neutral0,
    primaryContainer = Neutral900,
    onPrimaryContainer = Neutral0,
    secondary = Neutral500,
    onSecondary = Neutral0,
    background = Neutral1000,
    onBackground = Neutral0,
    surface = Neutral900,
    onSurface = Neutral0,
    surfaceVariant = Neutral800,
    onSurfaceVariant = Neutral250,
    outline = Neutral0Alpha20,
    outlineVariant = Neutral0Alpha20,
    error = Red500,
)

/**
 * 应用浅色模式 Material 3 配色方案。
 */
internal val LightColorScheme = lightColorScheme(
    tertiary = Green500,
    primary = Blue500,
    onPrimary = Neutral0,
    primaryContainer = Neutral100,
    onPrimaryContainer = Neutral1000,
    secondary = Neutral500,
    onSecondary = Neutral0,
    background = Neutral50,
    onBackground = Neutral1000,
    surface = Neutral0,
    onSurface = Neutral1000,
    surfaceVariant = Neutral100,
    onSurfaceVariant = Neutral650,
    outline = Neutral1000Alpha12,
    outlineVariant = Neutral700Alpha12,
    error = Red600,
)

/**
 * 应用核心主题提供组件。
 *
 * 应用深色或浅色 Material 3 配色方案与排版规范，并将默认波纹（Ripple）替换为自定义按压反馈 [rememberUiIndication]。
 *
 * @param darkTheme 是否启用深色模式，默认跟随系统
 * @param content 子 Composable 内容插槽
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val swapped = LocalGeneralOptions.current.swapIncomeExpenseColors
    val colors = remember(colorScheme, swapped) { semanticColors(colorScheme, swapped) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
    ) {
        val feedback = rememberUiIndication()
        CompositionLocalProvider(
            LocalSemanticColors provides colors,
            LocalIndication provides feedback,
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}
