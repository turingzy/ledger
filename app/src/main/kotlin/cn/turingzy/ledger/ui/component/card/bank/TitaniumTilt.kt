package cn.turingzy.ledger.ui.component.card.bank

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect

private val restingTilt = mutableStateOf(Offset.Zero)

/** 平滑追踪设备重力方向，静态预览直接使用零倾角。 */
@Composable
internal fun rememberTitaniumTilt(enabled: Boolean): State<Offset> {
    if (!enabled) return restingTilt

    val gravity by rememberGravityTilt()
    val tiltSpring = remember { spring<Float>(dampingRatio = .84f, stiffness = Spring.StiffnessMediumLow) }
    val x = animateFloatAsState(gravity.x, tiltSpring, label = "Titanium tilt X")
    val y = animateFloatAsState(gravity.y, tiltSpring, label = "Titanium tilt Y")
    return remember(x, y) {
        derivedStateOf { Offset(x.value, y.value).limitToUnitCircle() }
    }
}

/**
 * 监听设备重力感应器以提供倾斜向量。
 *
 * 在 Activity 处于活跃状态（Resumed）时注册系统重力传感器监听，自动根据当前屏幕旋转方向
 * （0°/90°/180°/270°）校准重力向量，并在页面暂停或销毁时注销监听并重置倾斜量。
 */
@Composable
private fun rememberGravityTilt(): State<Offset> {
    val view = LocalView.current
    val tilt = remember(view) { mutableStateOf(Offset.Zero) }

    LifecycleResumeEffect(view) {
        val manager = view.context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val screenGravity = when (view.display?.rotation) {
                    Surface.ROTATION_90 -> Offset(-y, -x)
                    Surface.ROTATION_180 -> Offset(-x, y)
                    Surface.ROTATION_270 -> Offset(y, x)
                    else -> Offset(x, -y)
                }
                tilt.value = (screenGravity / SensorManager.GRAVITY_EARTH).limitToUnitCircle()
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose {
            manager?.unregisterListener(listener)
            tilt.value = Offset.Zero
        }
    }
    return tilt
}

/**
 * 将二维偏移向量的模长限制在单位圆内（最大长度为 1.0）。
 */
private fun Offset.limitToUnitCircle(): Offset = this / getDistance().coerceAtLeast(1f)
