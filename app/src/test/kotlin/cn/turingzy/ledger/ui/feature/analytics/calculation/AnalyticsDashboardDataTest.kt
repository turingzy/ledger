package cn.turingzy.ledger.ui.feature.analytics.calculation

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.category.CategoryWithIcon
import cn.turingzy.ledger.model.category.Icon
import cn.turingzy.ledger.model.transaction.Transaction
import cn.turingzy.ledger.model.transaction.TransactionDetail
import cn.turingzy.ledger.model.transaction.TransactionType
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class AnalyticsDashboardDataTest {
    private val date = LocalDate.of(2024, 2, 29)
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun dailyTotalsKeepExactCentsAndExcludeTransfersAndDeletedRecords() {
        val days = analyticsDays(listOf(
            entry(1L, TransactionType.EXPENSE, 10L), entry(2L, TransactionType.EXPENSE, 20L),
            entry(3L, TransactionType.INCOME, 123L), entry(4L, TransactionType.TRANSFER, 9999L),
            entry(5L, TransactionType.EXPENSE, 8888L, deleted = true),
        ), zone)
        assertEquals(AnalyticsDay(30L, 123L, expenseCount = 2), days[date])
        assertEquals(1, days.size)
    }

    @Test
    fun cumulativeSeriesIncludesLeapDayAndRetainsZeroSpendDays() {
        val values = cumulativeExpenses(mapOf(date.minusDays(2) to AnalyticsDay(10L), date to AnalyticsDay(20L)), YearMonth.from(date))
        assertEquals(29, values.size)
        assertEquals(10L, values[27])
        assertEquals(30L, values[28])
    }

    @Test
    fun monthHistoryIncludesMissingMonthsAndNegativeBalanceAcrossYearBoundary() {
        val months = monthlyAnalytics(mapOf(LocalDate.of(2023, 12, 31) to AnalyticsDay(1000L, 300L)), YearMonth.of(2024, 3))
        assertEquals(6, months.size)
        assertEquals(YearMonth.of(2023, 10), months.first().month)
        assertEquals(-700L, months.single { it.month == YearMonth.of(2023, 12) }.balance)
        assertEquals(0L, months.last().expense)
    }

    @Test
    fun predictionRoundsCentsAndZeroDaysDoNotDivideByZero() {
        assertEquals(31L, projectExpense(10L, 3, 9) + projectExpense(1L, 3, 3))
        assertEquals(0L, projectExpense(100L, 0, 31))
        assertEquals(33L, projectExpense(10L, 3, 10))
    }

    @Test
    fun drillDownTransactionsExcludeDeletedAndTransfersAndKeepIncomeSign() {
        val transactions = analyticsTransactions(listOf(
            entry(1L, TransactionType.EXPENSE, 10L),
            entry(2L, TransactionType.INCOME, 20L),
            entry(3L, TransactionType.TRANSFER, 30L),
            entry(4L, TransactionType.EXPENSE, 40L, deleted = true),
        ), zone)
        assertEquals(listOf(1L, 2L), transactions.map { it.id })
        assertEquals(TransactionType.INCOME, transactions.last().type)
        assertEquals(date, transactions.first().date)
        assertEquals("餐饮", transactions.first().category?.category?.name)
        assertEquals(java.time.LocalTime.MIDNIGHT, transactions.first().time)
    }

    @Test
    fun topTransactionsRankSingleEntriesByPrimaryAmountAndLimitEachType() {
        val foreignExpense = entry(40L, TransactionType.EXPENSE, 5L).let { detail ->
            detail.copy(
                account = null,
                transaction = detail.transaction.copy(
                    accountId = null, unassignedCurrency = "USD", baseCurrency = "CNY", baseAmount = 35L,
                ),
            )
        }
        val entries = (1L..22L).map { entry(it, TransactionType.EXPENSE, it) } + listOf(
            foreignExpense,
            entry(41L, TransactionType.EXPENSE, 100L, deleted = true),
            entry(42L, TransactionType.TRANSFER, 100L),
            entry(43L, TransactionType.INCOME, 200L),
        )

        val expenses = topAnalyticsTransactions(entries, TransactionType.EXPENSE, "CNY", zone)
        val income = topAnalyticsTransactions(entries, TransactionType.INCOME, "CNY", zone)

        assertEquals(listOf(40L) + (22L downTo 14L).toList(), expenses.map { it.id })
        assertEquals(35L, expenses.first().primaryAmount)
        assertEquals(5L, expenses.first().amount)
        assertEquals(listOf(43L), income.map { it.id })
    }

    @Test
    fun topTransactionsAggregateOnlyRankedEntriesByCategoryId() {
        val entries = (1L..11L).map { id ->
            val detail = entry(id, TransactionType.EXPENSE, id)
            val categoryId = if (id == 11L || id == 1L) 2L else 1L
            detail.copy(category = detail.category.copy(category = detail.category.category.copy(id = categoryId)))
        }
        val top = topAnalyticsTransactions(entries, TransactionType.EXPENSE, "CNY", zone)
        val groups = groupTopAnalyticsTransactions(top)

        assertEquals(listOf(1L, 2L), groups.map { it.categoryId })
        assertEquals(listOf(54L, 11L), groups.map { it.totalAmount })
        assertEquals((10L downTo 2L).toList(), groups.first().transactions.map { it.id })
        assertEquals(listOf(11L), groups.last().transactions.map { it.id })
    }

    private fun entry(id: Long, type: TransactionType, amount: Long, deleted: Boolean = false) = TransactionDetail(
        Transaction(id = id, type = type, amount = amount, accountId = 1L, categoryId = 1L,
            transactionTime = date.atStartOfDay(zone).toInstant().toEpochMilli(), isDeleted = deleted),
        Account(id = 1L, name = "测试", type = AccountType.DEBIT),
        category = CategoryWithIcon(Category(id = 1L, name = "餐饮", type = CategoryType.EXPENSE, iconId = 1L),
            Icon(id = 1L, keyName = "food", displayName = "餐饮", iconUri = "res://")),
    )
}
