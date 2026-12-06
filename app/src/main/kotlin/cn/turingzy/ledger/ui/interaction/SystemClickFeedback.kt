package cn.turingzy.ledger.ui.interaction

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.SoundEffectConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView
import cn.turingzy.ledger.ui.LocalGeneralOptions

/**
 * 系统级点击反馈行为（触感与音效）的 [CompositionLocal]，便于在对话框或特殊容器中与宿主视图共享相同的反馈逻辑。
 */
internal val LocalSystemClickFeedback = staticCompositionLocalOf<(() -> Unit)?> { null }

/** 关闭应用震动时供 Compose 控件使用的空反馈实现。 */
internal object DisabledHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/**
 * 记住并返回一个触发系统标准点击反馈的函数。
 *
 * 对话框与导航可共用宿主回调。短震动走系统振动服务，点击音效仍由宿主 View 播放。
 *
 * @return 触发点击反馈的无参回调函数
 */
@Composable
internal fun rememberSystemClickFeedback(): () -> Unit {
    LocalSystemClickFeedback.current?.let { return it }
    val view = LocalView.current
    val hapticsEnabled = LocalGeneralOptions.current.hapticFeedback
    return remember(view, hapticsEnabled) {
        val vibrator = if (hapticsEnabled) {
            view.context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            null
        }
        {
            vibrator?.playTouchClick()
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
    }
}

private val clickEffect = VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)

/** 把按键短震动交给系统按触摸反馈设置处理。 */
@Suppress("DEPRECATION") // Android 12 的振动接口使用 AudioAttributes。
private fun Vibrator.playTouchClick() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrate(clickEffect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
    } else {
        vibrate(clickEffect, AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
    }
}
