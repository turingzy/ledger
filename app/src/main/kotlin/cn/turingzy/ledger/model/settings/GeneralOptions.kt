package cn.turingzy.ledger.model.settings

import kotlinx.serialization.Serializable

/** 可即时修改的交互、显示和记账偏好。 */
@Serializable
data class GeneralOptions(
    val swapIncomeExpenseColors: Boolean = false,
    val hapticFeedback: Boolean = true,
    val copyWithCurrentTime: Boolean = false,
    val navigationOrder: List<String> = emptyList(),
)
