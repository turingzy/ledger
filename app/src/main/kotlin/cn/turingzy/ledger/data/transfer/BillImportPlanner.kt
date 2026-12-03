package cn.turingzy.ledger.data.transfer

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.transfer.BillParseRule
import cn.turingzy.ledger.model.transfer.billImportFallbackCategory
import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.transaction.Transaction
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.model.currency.convertCents
import cn.turingzy.ledger.model.settings.supportedCurrencyCodes

/**
 * 账单导入规划器。
 *
 * 负责依据解析规则（[BillParseRule]）对原始表格数据进行表头定位、字段映射、数据转换和完整性校验，
 * 将文本行构建为合法的 [Transaction] 交易列表。
 */
object BillImportPlanner {
    /**
     * 根据解析规则将表格行数据转换为待导入的交易记录列表。
     *
     * 处理逻辑包括：
     * 1. 校验规则有效性并定位表头行（包含交易时间列与金额列）。
     * 2. 逐行解析收支类型、金额、账户、分类、转账信息及多币种汇率换算数据。
     * 3. 提取来源交易流水号生成用于去重的导入键（`importKey`）。
     * 4. 捕获格式错误或非法行并包装为带明确行号的异常信息。
     *
     * @param rows 原始账单二维文本数据。
     * @param rule 账单解析映射规则。
     * @param selectedAccountId 用户选择的导入账户 ID，空值表示不关联账户。
     * @param accounts 当前系统内的账户列表，用于账户查找与币种核验。
     * @param categories 当前系统内的分类列表，用于收支分类匹配。
     * @param defaultCurrency 无账户且文件未提供币种时使用的汇总币种。
     * @return 解析完成的 [Transaction] 列表。
     * @throws IllegalArgumentException 当规则无效、缺少必要表头、数据行内容不合法或未匹配到有效账单时抛出。
     */
    fun plan(
        rows: List<List<String>>,
        rule: BillParseRule,
        selectedAccountId: Long?,
        accounts: List<Account>,
        categories: List<Category>,
        defaultCurrency: String,
    ): List<Transaction> {
        require(rule.valid) { "解析规则无效" }
        val start = requireNotNull(rule.startRow.toIntOrNull()) - 1
        require(start in rows.indices) { "起始行超出文件范围" }
        val amountColumns = rule.mappedAmountColumns
        val noteColumns = rule.mappedNoteColumns
        val requiredColumns = listOf(rule.dateColumn.trim()) + amountColumns
        val headerIndex = (0 until start).lastOrNull { index ->
            rows[index].map(String::trim).containsAll(requiredColumns)
        } ?: error("找不到交易时间或金额列，请检查解析规则和起始行")
        val header = rows[headerIndex].map(String::trim)
        require(header.filter { it.isNotEmpty() }.distinct().size == header.count { it.isNotEmpty() }) { "账单包含重复列名" }
        val typeColumn = rule.typeColumn.trim()
        require(typeColumn.isEmpty() || typeColumn in header) { "找不到交易类型列：${rule.typeColumn}" }
        val columnIndices = header.withIndex().filter { it.value.isNotEmpty() }.associate { it.value to it.index }
        val pending = rows.drop(start).mapIndexedNotNull { index, row ->
            if (row.all { it.isBlank() }) return@mapIndexedNotNull null
            try {
                fun field(name: String) = columnIndices[name.trim()]?.let(row::getOrNull)?.trim().orEmpty()
                val signed = amountColumns.fold(0L) { total, column ->
                    val cents = field(column).takeIf(String::isNotEmpty)?.let(BillFileCodec::amount) ?: 0L
                    Math.addExact(total, cents)
                }
                require(signed != Long.MIN_VALUE && signed != 0L) { "合计金额必须非零且在有效范围内" }
                val type = when (val label = field(typeColumn)) {
                    "支出", "支", "借", "借方", "EXPENSE" -> TransactionType.EXPENSE
                    "收入", "收", "贷", "贷方", "INCOME" -> TransactionType.INCOME
                    "转账", "TRANSFER" -> TransactionType.TRANSFER
                    "" -> if (typeColumn.isEmpty()) TransactionType.EXPENSE else error("未指定交易类型")
                    else -> error("无法识别交易类型：$label")
                }
                val currency = field("币种")
                val account = selectedAccountId?.let { id ->
                    accounts.singleOrNull { it.id == id } ?: error("导入账户已删除")
                }
                require(account != null || type != TransactionType.TRANSFER) { "导入转账时请选择转出账户" }
                require(account == null || currency.isEmpty() || currency == account.currency) { "账单币种与账户不一致" }
                val unassignedCurrency = if (account == null) currency.ifEmpty { defaultCurrency } else null
                require(unassignedCurrency == null || unassignedCurrency in supportedCurrencyCodes) { "不支持的账单币种：$currency" }
                val categoryType = CategoryType.valueOf(type.name)
                val categoryName = field(rule.categoryColumn)
                val defaultCategoryId = when (type) {
                    TransactionType.EXPENSE -> rule.expenseCategoryId
                    TransactionType.INCOME -> rule.incomeCategoryId
                    TransactionType.TRANSFER -> null
                }
                val category = categories.singleOrNull { it.name == categoryName && it.type == categoryType }
                    ?: categories.firstOrNull { it.id == defaultCategoryId && it.type == categoryType }
                    ?: billImportFallbackCategory(categoryType, categories)
                    ?: error("找不到匹配的分类")
                val note = noteColumns.map(::field).filter(String::isNotEmpty).joinToString("\n").ifEmpty { null }
                val target = if (type == TransactionType.TRANSFER) accounts.singleOrNull { it.name == field("转入账户") }
                    ?: error("找不到转入账户") else null
                require(target == null || target.id != account?.id) { "转账账户或币种无效" }
                val transferred = if (target == null) null else field("转入金额").takeIf { it.isNotBlank() }?.let(BillFileCodec::amount)
                require(transferred == null || transferred > 0L && (target?.currency != account?.currency || transferred == kotlin.math.abs(signed))) { "转入金额无效" }
                val baseCurrency = field("主要货币").takeIf { it.isNotBlank() }
                val baseRate = field("主要货币汇率").takeIf { it.isNotBlank() }
                val baseAmount = field("主要货币金额").takeIf { it.isNotBlank() }?.let(BillFileCodec::amount)
                if (baseCurrency != null || baseRate != null || baseAmount != null) {
                    require(baseCurrency in supportedCurrencyCodes && baseRate != null && baseAmount != null &&
                        convertCents(kotlin.math.abs(signed), baseRate) == baseAmount) { "主要货币换算数据无效" }
                }
                Transaction(type = type, amount = kotlin.math.abs(signed), accountId = account?.id, unassignedCurrency = unassignedCurrency, toAccountId = target?.id,
                    categoryId = category.id, transactionTime = BillFileCodec.timestamp(field(rule.dateColumn)), note = note,
                    toAmount = transferred, baseCurrency = baseCurrency, baseRate = baseRate, baseAmount = baseAmount,
                    baseRateDate = field("汇率日期").takeIf { it.isNotBlank() },
                    importKey = field("来源交易号").ifBlank {
                        listOf("交易号", "交易单号", "流水号", "交易流水号").firstNotNullOfOrNull { column ->
                            field(column).takeIf { it.isNotBlank() && it != "-" }?.let { "$column:$it" }
                        }.orEmpty()
                    }.ifBlank { null })
            } catch (error: ArithmeticException) {
                throw IllegalArgumentException("第 ${start + index + 1} 行：金额超出范围或小数位超过两位", error)
            } catch (error: IllegalArgumentException) {
                throw IllegalArgumentException("第 ${start + index + 1} 行：${error.message}", error)
            } catch (error: IllegalStateException) {
                throw IllegalArgumentException("第 ${start + index + 1} 行：${error.message}", error)
            }
        }
        require(pending.isNotEmpty()) { "没有可导入的账单" }
        return pending
    }
}
