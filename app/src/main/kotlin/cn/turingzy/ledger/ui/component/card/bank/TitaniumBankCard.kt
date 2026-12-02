package cn.turingzy.ledger.ui.component.card.bank

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.ui.theme.LedgerShapes

// 主卡的 18dp 圆角约占短边的 9%，缩略图沿用这个比例。
private val ThumbnailShape = RoundedCornerShape(percent = 9)
private const val GravityTiltDegrees = 4.6f

/**
 * 渲染账户与卡面预览共用的卡面材质、封面图片及光影。
 *
 * @param motionEnabled 是否根据设备重力方向调整倾斜和光影。
 * @param thumbnail 使用低分辨率封面和静态光影，按原始卡面比例绘制缩略图。
 */
@Composable
internal fun TitaniumBankCard(
    template: CardTemplate?,
    modifier: Modifier = Modifier,
    motionEnabled: Boolean = true,
    aspectRatio: Float = BankCardAspectRatio,
    thumbnail: Boolean = false,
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
    }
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
