package cn.turingzy.ledger.model.transfer

import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import kotlinx.serialization.Serializable

/** 将账单表头映射到交易字段，并指定可选的收支兜底分类。 */
@Serializable
data class BillParseRule(
    val id: Long,
    val name: String = "",
    val startRow: String = "2",
    val dateColumn: String = "",
    val typeColumn: String = "",
    val categoryColumn: String = "",
    val amountColumns: List<String> = emptyList(),
    val noteColumns: List<String> = emptyList(),
    val expenseCategoryId: Long? = null,
    val incomeCategoryId: Long? = null,
) {
    val mappedAmountColumns: List<String> get() = entries(amountColumns)
    val mappedNoteColumns: List<String> get() = entries(noteColumns)

    val valid: Boolean
        get() = name.isNotBlank() && (startRow.toIntOrNull() ?: 0) >= 2 &&
            dateColumn.isNotBlank() && mappedAmountColumns.isNotEmpty()

    /** 忽略空白或重复输入，并保留列的配置顺序。 */
    private fun entries(values: List<String>): List<String> =
        values.map(String::trim).filter(String::isNotEmpty).distinct()

    companion object {
        /** 内置 Ledger 导出格式及常见的银行、收支表头映射。 */
        fun defaults() = listOf(
            BillParseRule(1, "通用账单", dateColumn = "交易时间", amountColumns = listOf("金额"),
                typeColumn = "收支类型", categoryColumn = "分类", noteColumns = listOf("备注")),
            BillParseRule(2, "银行流水", dateColumn = "交易日期", amountColumns = listOf("交易金额"),
                typeColumn = "借贷标志", noteColumns = listOf("摘要")),
            BillParseRule(3, "收支明细", dateColumn = "日期", amountColumns = listOf("金额"),
                typeColumn = "收支", categoryColumn = "类别", noteColumns = listOf("说明")),
        )
    }
}

/** 找到指定交易类型的系统兜底分类，兼容历史账本中的“其他支出”和“其他收入”。 */
internal fun billImportFallbackCategory(type: CategoryType, categories: List<Category>): Category? {
    val names = when (type) {
        CategoryType.EXPENSE -> listOf("其他支出", "其他", "其他分类")
        CategoryType.INCOME -> listOf("其他收入", "其他", "其他分类")
        CategoryType.TRANSFER -> listOf("转账")
    }
    return names.firstNotNullOfOrNull { name ->
        categories.firstOrNull { it.type == type && it.name == name && !it.isDeleted }
    }
}
