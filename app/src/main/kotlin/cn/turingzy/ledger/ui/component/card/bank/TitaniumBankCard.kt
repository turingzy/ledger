package cn.turingzy.ledger.ui.component.card.bank

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.theme.LedgerShapes

// 主卡的 18dp 圆角约占短边的 9%，缩略图沿用这个比例。
private val ThumbnailShape = RoundedCornerShape(percent = 9)
private const val GravityTiltDegrees = 4.6f
internal const val BankCardMarkInset = .057f

/**
 * 渲染账户与卡面预览共用的卡面材质、封面图片及光影。
 *
 * @param motionEnabled 是否根据设备重力方向调整倾斜和光影。
 * @param thumbnail 使用低分辨率封面和静态光影，按原始卡面比例绘制缩略图。
 * @param foreground 随卡面一起倾斜的内容，默认卡面预览无需提供。
 */
@Composable
internal fun TitaniumBankCard(
    template: CardTemplate?,
    modifier: Modifier = Modifier,
    motionEnabled: Boolean = true,
    aspectRatio: Float = BankCardAspectRatio,
    thumbnail: Boolean = false,
    foreground: @Composable (BoxScope.() -> Unit)? = null,
) {
    val preset = template.titaniumPreset()
    val imageUri = template.titaniumImageUri()
    val inspection = LocalInspectionMode.current
    val image = rememberTitaniumCardImage(imageUri, preset.base.toArgb(), maxEdgePx = if (thumbnail) 256 else 1536)
    val dark = image?.luminance?.let { it < .20 } ?: preset.dark
    val tilt = rememberTitaniumTilt(motionEnabled && !inspection && !thumbnail)
    val faceShape = if (thumbnail) ThumbnailShape else LedgerShapes.bankCard
    Box(
        modifier.aspectRatio(aspectRatio)
            .graphicsLayer {
                val angle = tilt.value
                rotationX = -angle.y * GravityTiltDegrees
                rotationY = angle.x * GravityTiltDegrees
                cameraDistance = (size.width * 1.4f).coerceAtLeast(1f)
                shape = faceShape
                clip = true
                shadowElevation = if (thumbnail) 0f else 6.dp.toPx()
                ambientShadowColor = Color.Black.copy(alpha = .36f)
                spotShadowColor = Color.Black.copy(alpha = .30f)
            }
            .titaniumEdge(dark, faceShape),
    ) {
        if (image == null) {
            TitaniumMaterial(preset, tilt, Modifier.matchParentSize())
            if (imageUri == null && (template == null || BuiltInCardFace.forTemplate(template) != null)) {
                CardFaceEngraving(dark, Modifier.matchParentSize())
            }
            if (Build.VERSION.SDK_INT < 33 || inspection) TitaniumFallbackReflection(tilt, Modifier.matchParentSize())
        } else {
            val reflection = if (Build.VERSION.SDK_INT >= 33 && !inspection) {
                Modifier.titaniumImageReflection(tilt)
            } else Modifier
            Box(Modifier.matchParentSize().then(reflection).background(preset.base)) {
                Image(
                    bitmap = image.bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            if (Build.VERSION.SDK_INT < 33 || inspection) TitaniumFallbackReflection(tilt, Modifier.matchParentSize())
        }
        foreground?.invoke(this)
    }
}

/** 在材质上绘制字标和波纹，用下缘微光表现凹刻。 */
@Composable
private fun CardFaceEngraving(dark: Boolean, modifier: Modifier) {
    val name = stringResource(R.string.app_name)
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier.drawWithCache {
        val inset = size.width * BankCardMarkInset
        val nameTop = size.height * .067f
        val wordmark = textMeasurer.measure(
            text = name,
            style = TextStyle(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.width * .105f).toSp(),
                letterSpacing = (-.025f).em,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            softWrap = false,
            maxLines = 1,
        )
        val waveSpacing = size.width * .024f
        val recessHalfWidth = size.width * .0047f
        val waveCenter = Offset(
            x = size.width - inset - waveSpacing * 4f - recessHalfWidth,
            y = nameTop + wordmark.size.height / 2f,
        )
        val bevel = size.width * .003f
        val groove = if (dark) Color.Black.copy(alpha = .66f) else Color(0xFF5F4E40).copy(alpha = .58f)
        val shine = if (dark) Color(0xFFA8C8CB).copy(alpha = .52f) else Color(0xFFFFFCF3).copy(alpha = .78f)

        val recesses = Path().apply {
            repeat(4) { index ->
                val radius = waveSpacing * (index + 1)
                val outer = Offset(radius + recessHalfWidth, (radius + recessHalfWidth) * .83f)
                val inner = Offset(radius - recessHalfWidth, (radius - recessHalfWidth) * .83f)
                arcTo(Rect(waveCenter - outer, waveCenter + outer), -30f, 60f, forceMoveTo = true)
                arcTo(Rect(waveCenter - inner, waveCenter + inner), 27f, -54f, forceMoveTo = false)
                close()
            }
        }

        onDrawBehind {
            translate(top = bevel) {
                drawText(wordmark, color = shine, topLeft = Offset(inset, nameTop))
                drawPath(recesses, color = shine)
            }
            drawText(wordmark, color = groove, topLeft = Offset(inset, nameTop))
            drawPath(recesses, color = groove)
        }
    }) {}
}

/**
 * 为钛金属卡片边缘绘制微斜切的高光金属边框。
 *
 * @param dark 卡片背景是否偏暗，用于调整边框白反光与暗部阴影的透明度。
 */
private fun Modifier.titaniumEdge(dark: Boolean, shape: RoundedCornerShape): Modifier = drawWithCache {
    val corner = shape.topStart.toPx(size, this)
    val stroke = corner * (.75.dp / LedgerShapes.bankCardRadius)
    val inset = stroke / 2f
    val radius = corner - inset
    val edge = Brush.linearGradient(
        0f to Color.White.copy(alpha = if (dark) .42f else .86f),
        .48f to Color.White.copy(alpha = if (dark) .08f else .20f),
        .82f to Color.Black.copy(alpha = if (dark) .22f else .16f),
        1f to Color.White.copy(alpha = if (dark) .23f else .61f),
        end = Offset(size.width * .76f, size.height),
    )
    onDrawWithContent {
        drawContent()
        drawRoundRect(
            edge,
            topLeft = Offset(inset, inset),
            size = Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
            cornerRadius = CornerRadius(radius),
            style = Stroke(stroke),
        )
    }
}
