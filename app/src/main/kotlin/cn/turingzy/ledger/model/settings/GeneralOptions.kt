package cn.turingzy.ledger.model.settings


/** 可即时修改的交互、显示和记账偏好。 */
data class GeneralOptions(
    val swapIncomeExpenseColors: Boolean = false,
    val hapticFeedback: Boolean = true,
    val copyWithCurrentTime: Boolean = false,
)
