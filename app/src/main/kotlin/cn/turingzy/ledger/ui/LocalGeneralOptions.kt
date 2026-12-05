package cn.turingzy.ledger.ui

import androidx.compose.runtime.compositionLocalOf
import cn.turingzy.ledger.model.settings.GeneralOptions

/** 全局界面和记账入口共用即时生效的常规偏好。 */
internal val LocalGeneralOptions = compositionLocalOf { GeneralOptions() }
