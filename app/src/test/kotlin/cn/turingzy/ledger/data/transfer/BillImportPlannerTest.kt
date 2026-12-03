package cn.turingzy.ledger.data.transfer

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.transfer.BillParseRule
import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.transaction.TransactionType
import org.junit.Assert.*
import org.junit.Test

class BillImportPlannerTest {
    private val rule = BillParseRule.defaults().first()
    private val accounts = listOf(Account(1, "现金", AccountType.WALLET), Account(2, "银行卡", AccountType.DEBIT))
    private val categories = listOf(Category(1, "其他支出", CategoryType.EXPENSE, 1), Category(2, "其他收入", CategoryType.INCOME, 1), Category(3, "转账", CategoryType.TRANSFER, 1))
    private val header = listOf("交易时间", "金额", "收支类型", "分类", "备注", "账户", "转入账户", "币种")
    private fun row(type: String, amount: String = "0.01", account: String = "现金", target: String = "", currency: String = "CNY") =
        listOf("2026-11-14 12:00:00", amount, type, "", "备注", account, target, currency)

    private fun plan(rows: List<List<String>>, custom: BillParseRule = rule, accountId: Long? = null) =
        BillImportPlanner.plan(listOf(header) + rows, custom, accountId, accounts, categories, "CNY")

    @Test fun importsAllTypesIntoSelectedAccountAndResolvesTransferDestination() {
        val planned = plan(listOf(row("支出"), row("收入", "12.34"), row("转账", "100", target = "银行卡")), accountId = 1)
        assertEquals(listOf(1L, 1234L, 10000L), planned.map { it.amount })
        assertEquals(listOf(1L, 2L, 3L), planned.map { it.categoryId })
        assertEquals(listOf(1L, 1L, 1L), planned.map { it.accountId })
        assertEquals(2L, planned.last().toAccountId)
    }
    @Test fun unassignedImportIgnoresFileAccountsAndPreservesOriginalCurrency() {
        val planned = plan(listOf(row("支出", currency = "USD"), row("收入", account = "不存在", currency = "EUR")))
        assertTrue(planned.all { it.accountId == null && it.toAccountId == null })
        assertEquals(listOf("USD", "EUR"), planned.map { it.unassignedCurrency })
    }

    @Test fun unassignedImportWithoutCurrencyUsesReportingCurrency() {
        val rows = listOf(header.take(5), row("支出").take(5))
        val entry = BillImportPlanner.plan(rows, rule, null, emptyList(), categories, "EUR").single()
        assertNull(entry.accountId)
        assertEquals("EUR", entry.unassignedCurrency)
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("支出", currency = "UNKNOWN"))) }
    }

    @Test fun invalidLaterRowRejectsWholePlan() {
        val error = assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("支出"), row("支出", "无效金额"))) }
        assertTrue(error.message.orEmpty().contains("第 3 行"))
    }
    @Test fun rejectsMissingAccountAndAmbiguousTransfers() {
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("支出")), accountId = 99) }
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("转账", target = "银行卡"))) }
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("转账", target = "现金")), accountId = 1) }
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("转账")), accountId = 1) }
    }
    @Test fun rejectsMoneyOverflowAndZero() {
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("支出", "92233720368547758.08"))) }
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("支出", "0"))) }
    }
    @Test fun dataStartRowSkipsPreambleAndSelectedAccountOverridesSource() {
        val rows = listOf(listOf("账单明细"), header, row("支出", "19"), row("支出", account = "不存在"))
        val planned = BillImportPlanner.plan(rows, rule.copy(startRow = "4"), 2, accounts, categories, "CNY")
        assertEquals(2L, planned.single().accountId)
        assertEquals(1L, planned.single().amount)
    }
    @Test fun duplicateHeadersAndUnknownTypesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { BillImportPlanner.plan(listOf(header + "金额", row("支出")), rule, 1, accounts, categories, "CNY") }
        assertThrows(IllegalArgumentException::class.java) { plan(listOf(row("不计收支"))) }
    }
    @Test fun sourceIdsAreReadAndSurviveExportRoundTrips() {
        val external = BillImportPlanner.plan(listOf(header + "交易号", row("支出") + "abc123"), rule, null, accounts, categories, "CNY").single()
        assertEquals("交易号:abc123", external.importKey)
        val exported = BillImportPlanner.plan(listOf(header + "来源交易号", row("支出") + external.importKey.orEmpty()), rule, null, accounts, categories, "CNY").single()
        assertEquals(external.importKey, exported.importKey)
    }

    @Test fun sumsSignedAmountColumnsAndJoinsNonblankNotesInMappedOrder() {
        val custom = rule.copy(
            amountColumns = listOf("金额", "服务费", "优惠"),
            noteColumns = listOf("商品", "备注", "空列"),
        )
        val rows = listOf(
            header + listOf("服务费", "优惠", "商品", "空列"),
            row("借方", "100") + listOf("", "-20", "拿铁", ""),
            row("贷方", "50") + listOf("1.25", "", "", ""),
        )
        val planned = BillImportPlanner.plan(rows, custom, 2, accounts, categories, "CNY")
        assertEquals(listOf(8000L, 5125L), planned.map { it.amount })
        assertEquals(listOf(TransactionType.EXPENSE, TransactionType.INCOME), planned.map { it.type })
        assertEquals(listOf("拿铁\n备注", "备注"), planned.map { it.note })
        assertEquals(listOf(2L, 2L), planned.map { it.accountId })
    }

    @Test fun matchedCategoryIsPreservedAndDefaultsOnlyFillBlankOrUnmatchedCategories() {
        val extraCategories = listOf(
            Category(4, "餐饮", CategoryType.EXPENSE, 1),
            Category(5, "生活", CategoryType.EXPENSE, 1),
            Category(6, "工资", CategoryType.INCOME, 1),
        )
        val custom = rule.copy(expenseCategoryId = 5, incomeCategoryId = 6)
        val rows = listOf(
            header,
            row("支出").toMutableList().apply { set(3, "餐饮") },
            row("支出").toMutableList().apply { set(3, "未知分类") },
            row("收入").toMutableList().apply { set(3, "餐饮") },
            row("收入"),
        )
        val planned = BillImportPlanner.plan(rows, custom, null, accounts, categories + extraCategories, "CNY")
        assertEquals(listOf(4L, 5L, 6L, 6L), planned.map { it.categoryId })
    }

    @Test fun unmappedCategoriesUseOtherForEachType() {
        val genericCategories = categories.map { category ->
            if (category.type == CategoryType.TRANSFER) category else category.copy(name = "其他")
        }
        val planned = BillImportPlanner.plan(listOf(header, row("支出"), row("收入")), rule, null, accounts, genericCategories, "CNY")
        assertEquals(listOf(1L, 2L), planned.map { it.categoryId })
    }

    @Test fun invalidAmountSumAndTypeValueReferenceTheDataRow() {
        val extraHeader = header + "调整"
        val custom = rule.copy(amountColumns = listOf("金额", "调整"))
        val examples = listOf(
            row("支出", "92233720368547758.07") + "0.01",
            row("支出", "5") + "-5",
            row("支出", "5") + "非法金额",
            row("不明", "5") + "",
        )
        examples.forEach { data ->
            val error = assertThrows(IllegalArgumentException::class.java) {
                BillImportPlanner.plan(listOf(extraHeader, data), custom, 2, accounts, categories, "CNY")
            }
            assertTrue(error.message.orEmpty().contains("第 2 行"))
        }
    }

}
