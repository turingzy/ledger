package cn.turingzy.ledger.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** 图表装饰随主题变化，与收支金额的换色设置独立。 */
@Immutable
data class ChartColors(
    val infoBackground: Color,
    val accent: Color,
    val calendarHeat: List<Color>,
)

/** 保留当前图表浮层和消费日历的浅、深色配色。 */
internal fun chartColors(scheme: ColorScheme, lightSurface: Boolean): ChartColors {
    val surface = scheme.surface
    val accent = scheme.tertiary
    val infoBackground = if (lightSurface) lerp(surface, scheme.surfaceVariant, 0.48f) else scheme.surfaceVariant
    val calendarHeat = if (surface.luminance() >= 0.5f) {
        listOf(infoBackground, lerp(surface, accent, .35f), lerp(surface, accent, .85f),
            lerp(accent, scheme.onSurface, .32f), lerp(accent, scheme.onSurface, .55f))
    } else {
        listOf(infoBackground, lerp(infoBackground, accent, .18f), lerp(infoBackground, accent, .40f),
            lerp(infoBackground, accent, .70f), accent)
    }
    return ChartColors(infoBackground, accent, calendarHeat)
}

/**
 * 为多个分类动态生成辨识度高的图表配色序列。
 *
 * 采用黄金分割角度分布 HSV 色相，并在靠后分类中采用柔和中性色过渡。
 *
 * @param count 分类数量。
 * @param seed 主题种子基准色。
 * @param surface 界面表面背景色（用于明暗适配）。
 * @param neutral 中性色基准。
 * @return 颜色列表。
 */
internal fun categoryShareColors(
    count: Int, seed: Color, surface: Color,
    neutral: Color = Color(seed.luminance(), seed.luminance(), seed.luminance()),
): List<Color> {
    val maximum = maxOf(seed.red, seed.green, seed.blue)
    val minimum = minOf(seed.red, seed.green, seed.blue)
    val difference = maximum - minimum
    val hue = if (difference == 0f) 0f else when (maximum) {
        seed.red -> 60f * ((seed.green - seed.blue) / difference % 6f)
        seed.green -> 60f * ((seed.blue - seed.red) / difference + 2f)
        else -> 60f * ((seed.red - seed.green) / difference + 4f)
    }
    val saturation = if (maximum == 0f) 0.65f else (difference / maximum).coerceIn(0.55f, 0.75f)
    val coloredCount = (count * 2 + 2) / 3
    return List(count) { index ->
        if (index >= coloredCount) {
            val progress = (index - coloredCount).toFloat() / (count - coloredCount - 1).coerceAtLeast(1)
            return@List lerp(neutral, surface, 0.08f + progress * 0.64f)
        }
        Color.hsv(((hue + index * 137.50776f) % 360f + 360f) % 360f, saturation,
            if (surface.luminance() < 0.5f) 0.92f else 0.78f)
    }
}

/**
 * 钛金属材质预设枚举。
 *
 * @property dark 卡面是否为暗色调（影响文字前景与边框的反差反色）。
 * @property base 材质的基础底色。
 */
internal enum class TitaniumPreset(val dark: Boolean, val base: Color) {
    /** 浅色彩虹钛：明亮钛金底色，伴随柔和的彩虹色泽衍射。 */
    IridescentLight(false, Sand100),

    /** 深色珍珠钛：深海蓝黑珍珠钛质感，带有同心各向异性径向拉丝光芒。 */
    PearlDark(true, Teal950),
}

/**
 * 材质内部彩色高光斑点描述。
 *
 * @property color 光斑颜色。
 * @property x 归一化横向中心坐标。
 * @property y 归一化纵向中心坐标。
 * @property radius 相对卡片宽度的归一化半径（保持纵横比下为正圆）。
 */
internal data class TitaniumGlow(val color: Color, val x: Float, val y: Float, val radius: Float)

// Radius is expressed in card widths so the highlights stay round at the card aspect ratio.
internal val titaniumGlows = mapOf(
    TitaniumPreset.IridescentLight to listOf(
        TitaniumGlow(Ivory100, .02f, .05f, .40f),
        TitaniumGlow(Sand300, .47f, .28f, .34f),
        TitaniumGlow(Violet200, .75f, .05f, .29f),
        TitaniumGlow(Sage200, 1.02f, .14f, .29f),
        TitaniumGlow(Violet300, .25f, .81f, .35f),
        TitaniumGlow(Peach300, .88f, .76f, .41f),
        TitaniumGlow(Sage300, .65f, 1.02f, .29f),
    ),
    TitaniumPreset.PearlDark to listOf(
        TitaniumGlow(Teal850, .28f, .51f, .34f),
        TitaniumGlow(Teal700, .63f, .36f, .36f),
        TitaniumGlow(Teal800, .78f, .49f, .28f),
    ),
)

/** 凹刻配色跟随卡面亮度，适配内置材质和用户图片。 */
internal fun titaniumEngravingColors(dark: Boolean): Pair<Color, Color> =
    if (dark) Neutral1000.copy(alpha = .66f) to Teal200.copy(alpha = .52f)
    else Brown700.copy(alpha = .58f) to Ivory50.copy(alpha = .78f)
