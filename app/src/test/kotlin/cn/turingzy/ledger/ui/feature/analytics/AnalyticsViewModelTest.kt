package cn.turingzy.ledger.ui.feature.analytics

import cn.turingzy.ledger.data.repository.currency.CurrencyRepository
import cn.turingzy.ledger.data.repository.currency.CurrencySelection
import io.mockk.every
import app.cash.turbine.test
import kotlinx.coroutines.flow.MutableStateFlow
import cn.turingzy.ledger.data.repository.transaction.TransactionRepository
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.category.Category
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.category.CategoryWithIcon
import cn.turingzy.ledger.model.category.Icon
import cn.turingzy.ledger.model.transaction.Transaction
import cn.turingzy.ledger.model.transaction.TransactionDetail
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.ui.component.picker.weekStart
import io.mockk.coVerify
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModelTest {

    private val transactionRepository: TransactionRepository = mockk(relaxed = true)
    private val currencies: CurrencyRepository = mockk()
    private val currencySelection = kotlinx.coroutines.flow.MutableStateFlow(CurrencySelection())
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: AnalyticsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { currencies.selection } returns currencySelection
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun uiState_initialSuccess_calculatesTotalsAndRankings() = runTest {
        val testTx1 = TransactionDetail(
            transaction = Transaction(
                id = 1L,
                type = TransactionType.EXPENSE,
                amount = 6000L,
                accountId = 1L,
                categoryId = 10L,
                transactionTime = System.currentTimeMillis(),
            ),
            account = Account(id = 1L, name = "Card", type = AccountType.DEBIT),
            category = CategoryWithIcon(
                category = Category(
                    id = 10L,
                    name = "Food",
                    type = CategoryType.EXPENSE,
                    iconId = 1L
                ),
                icon = Icon(id = 1L, keyName = "ic_food", displayName = "Food", iconUri = "res://"),
            ),
        )
        val testTx2 = TransactionDetail(
            transaction = Transaction(
                id = 2L,
                type = TransactionType.EXPENSE,
                amount = 4000L,
                accountId = 1L,
                categoryId = 20L,
                transactionTime = System.currentTimeMillis(),
            ),
            account = Account(id = 1L, name = "Card", type = AccountType.DEBIT),
            category = CategoryWithIcon(
                category = Category(
                    id = 20L,
                    name = "Transport",
                    type = CategoryType.EXPENSE,
                    iconId = 2L
                ),
                icon = Icon(
                    id = 2L,
                    keyName = "ic_bus",
                    displayName = "Transport",
                    iconUri = "res://"
                ),
            ),
        )

        coEvery {
            transactionRepository.getAmountSum(
                TransactionType.EXPENSE,
                any(),
                any(),
                "CNY",
            )
        } returns flowOf(10000L)
        coEvery {
            transactionRepository.getAmountSum(
                TransactionType.INCOME,
                any(),
                any(),
                "CNY",
            )
        } returns flowOf(25000L)
        coEvery {
            transactionRepository.getTransactionsBetween(
                any(),
                any(),
                "CNY",
            )
        } returns flowOf(listOf(testTx1, testTx2, testTx1.copy(transaction = testTx1.transaction.copy(id = 3L, type = TransactionType.INCOME, amount = 25000L))))

        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)

        viewModel.uiState.test {
            assertEquals(AnalyticsUiState.Loading, awaitItem())

            testDispatcher.scheduler.advanceUntilIdle()

            val successItem = awaitItem()
            assertTrue(successItem is AnalyticsUiState.Success)
            val success = successItem as AnalyticsUiState.Success

            assertEquals(10000L, success.totalExpense)
            assertEquals(25000L, success.totalIncome)
            assertEquals(15000L, success.balance)
            assertEquals(2, success.rankings.size)

            val topRanking = success.rankings.first()
            assertEquals("Food", topRanking.categoryName)
            assertEquals(6000L, topRanking.totalAmount)
            assertEquals(1, topRanking.transactions.size)
            assertEquals(6000L, topRanking.transactions.single().amount)
            assertEquals("", topRanking.transactions.single().note)
            assertEquals(testTx1, topRanking.transactions.single().detail)
            assertEquals(0.6f, topRanking.percentage, 0.01f)
        }
    }

    @Test
    fun setTimeScope_updatesScopeAndResetsOffset() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(
            emptyList()
        )

        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)

        viewModel.uiState.test {
            assertEquals(AnalyticsUiState.Loading, awaitItem())
            testDispatcher.scheduler.advanceUntilIdle()

            val initialSuccess = awaitItem()
            assertTrue(initialSuccess is AnalyticsUiState.Success)

            viewModel.setTimeScope(AnalyticsTimeScope.YEAR)
            testDispatcher.scheduler.advanceUntilIdle()

            val updatedSuccess = awaitItem()
            assertTrue(updatedSuccess is AnalyticsUiState.Success)
            assertEquals(
                AnalyticsTimeScope.YEAR,
                (updatedSuccess as AnalyticsUiState.Success).timeScope
            )
        }
    }

    @Test
    fun setCategoryType_switchesRankingsTarget() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(
            emptyList()
        )

        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)

        viewModel.uiState.test {
            assertEquals(AnalyticsUiState.Loading, awaitItem())
            testDispatcher.scheduler.advanceUntilIdle()

            val initialSuccess = awaitItem()
            assertTrue(initialSuccess is AnalyticsUiState.Success)

            viewModel.setCategoryType(CategoryType.INCOME)
            testDispatcher.scheduler.advanceUntilIdle()

            val updatedSuccess = awaitItem()
            assertTrue(updatedSuccess is AnalyticsUiState.Success)
            assertEquals(
                CategoryType.INCOME,
                (updatedSuccess as AnalyticsUiState.Success).categoryType
            )
        }
    }

    @Test
    fun selectPeriod_queriesFullCalendarPeriodAndNavigatesFromSelection() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(
            emptyList()
        )
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)
        val zone = ZoneId.systemDefault()
        val cases = listOf(
            Triple(AnalyticsTimeScope.WEEK, LocalDate.of(2020, 12, 31), LocalDate.of(2020, 12, 27)),
            Triple(AnalyticsTimeScope.MONTH, LocalDate.of(2024, 2, 29), LocalDate.of(2024, 2, 1)),
            Triple(AnalyticsTimeScope.YEAR, LocalDate.of(2024, 7, 15), LocalDate.of(2024, 1, 1)),
        )

        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()

            cases.forEach { (scope, selectedDate, expectedStart) ->
                viewModel.setTimeScope(scope)
                viewModel.selectPeriod(selectedDate)
                testDispatcher.scheduler.advanceUntilIdle()
                val selected = expectMostRecentItem() as AnalyticsUiState.Success
                assertEquals(scope, selected.timeScope)
                assertEquals(expectedStart, selected.periodStart)
                if (scope == AnalyticsTimeScope.WEEK) {
                    assertEquals("2020 12.27-2021 01.02", selected.periodDisplay)
                }

                val nextStart = when (scope) {
                    AnalyticsTimeScope.WEEK -> expectedStart.plusWeeks(1)
                    AnalyticsTimeScope.MONTH -> expectedStart.plusMonths(1)
                    AnalyticsTimeScope.THREE_MONTHS -> expectedStart.plusMonths(3)
                    AnalyticsTimeScope.YEAR -> expectedStart.plusYears(1)
                    AnalyticsTimeScope.ALL -> expectedStart
                }
                val startMillis = expectedStart.atStartOfDay(zone).toInstant().toEpochMilli()
                val endMillis = nextStart.atStartOfDay(zone).toInstant().toEpochMilli() - 1
                coVerify { transactionRepository.getTransactionsBetween(startMillis, endMillis, "CNY") }
                coVerify { transactionRepository.getTransactionsBetween(startMillis, endMillis, "CNY") }
                coVerify { transactionRepository.getTransactionsBetween(startMillis, endMillis, "CNY") }

                viewModel.navigatePeriod(1)
                testDispatcher.scheduler.advanceUntilIdle()
                assertEquals(nextStart, (awaitItem() as AnalyticsUiState.Success).periodStart)

                viewModel.navigatePeriod(-1)
                testDispatcher.scheduler.advanceUntilIdle()
                assertEquals(expectedStart, (awaitItem() as AnalyticsUiState.Success).periodStart)
            }
        }
    }

    @Test
    fun selectRange_queriesExactBoundariesAndScopeChangeRestoresCalendarPeriod() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(emptyList())
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)
        val start = LocalDate.of(2024, 2, 27)
        val end = LocalDate.of(2024, 3, 4)
        val zone = ZoneId.systemDefault()

        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()

            viewModel.selectRange(start, end)
            testDispatcher.scheduler.advanceUntilIdle()
            val selected = awaitItem() as AnalyticsUiState.Success
            assertEquals(start, selected.periodStart)
            assertEquals(end, selected.periodEnd)
            assertEquals("2024 02.27-03.04", selected.periodDisplay)
            val startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMillis = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            coVerify { transactionRepository.getTransactionsBetween(startMillis, endMillis, "CNY") }
            coVerify { transactionRepository.getTransactionsBetween(startMillis, endMillis, "CNY") }
            coVerify { transactionRepository.getTransactionsBetween(startMillis, endMillis, "CNY") }

            viewModel.setTimeScope(AnalyticsTimeScope.WEEK)
            testDispatcher.scheduler.advanceUntilIdle()
            val reset = awaitItem() as AnalyticsUiState.Success
            assertEquals(weekStart(LocalDate.now()), reset.periodStart)
            assertEquals(reset.periodStart.plusDays(6), reset.periodEnd)
        }
    }

    @Test
    fun confirmedCalendarMonth_navigatesByMonthAcrossLeapDay() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(emptyList())
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)

        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()
            viewModel.selectRange(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31))
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()
            viewModel.navigatePeriod(1)
            testDispatcher.scheduler.advanceUntilIdle()
            val february = awaitItem() as AnalyticsUiState.Success
            assertEquals(LocalDate.of(2024, 2, 1), february.periodStart)
            assertEquals(LocalDate.of(2024, 2, 29), february.periodEnd)
            viewModel.navigatePeriod(-1)
            testDispatcher.scheduler.advanceUntilIdle()
            val january = awaitItem() as AnalyticsUiState.Success
            assertEquals(LocalDate.of(2024, 1, 1), january.periodStart)
            assertEquals(LocalDate.of(2024, 1, 31), january.periodEnd)
        }
    }

    @Test
    fun threeMonthScope_navigatesWholeMonthsAcrossYearBoundary() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(emptyList())
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)

        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()
            viewModel.selectRange(LocalDate.of(2023, 12, 1), LocalDate.of(2024, 2, 29))
            testDispatcher.scheduler.advanceUntilIdle()
            val selected = awaitItem() as AnalyticsUiState.Success
            assertEquals(AnalyticsTimeScope.THREE_MONTHS, selected.timeScope)
            viewModel.navigatePeriod(1)
            testDispatcher.scheduler.advanceUntilIdle()
            val next = awaitItem() as AnalyticsUiState.Success
            assertEquals(LocalDate.of(2024, 3, 1), next.periodStart)
            assertEquals(LocalDate.of(2024, 5, 31), next.periodEnd)
            viewModel.navigatePeriod(-1)
            testDispatcher.scheduler.advanceUntilIdle()
            val previous = awaitItem() as AnalyticsUiState.Success
            assertEquals(selected.periodStart, previous.periodStart)
            assertEquals(selected.periodEnd, previous.periodEnd)
        }
    }

    @Test
    fun comparisonQueriesPreviousMonthAndUpdatesWithSelectedRange() = runTest {
        val zone = ZoneId.systemDefault()
        val januaryStart = LocalDate.of(2024, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val januaryEnd = LocalDate.of(2024, 2, 1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val februaryStart = LocalDate.of(2024, 2, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val februaryEnd = LocalDate.of(2024, 3, 1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), "CNY") } returns flowOf(0L)
        coEvery { transactionRepository.getAmountSum(TransactionType.INCOME, januaryStart, januaryEnd, "CNY") } returns flowOf(20000L)
        coEvery { transactionRepository.getAmountSum(TransactionType.EXPENSE, januaryStart, januaryEnd, "CNY") } returns flowOf(12000L)
        coEvery { transactionRepository.getAmountSum(TransactionType.INCOME, februaryStart, februaryEnd, "CNY") } returns flowOf(30000L)
        coEvery { transactionRepository.getAmountSum(TransactionType.EXPENSE, februaryStart, februaryEnd, "CNY") } returns flowOf(10000L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(emptyList())
        fun rows(income: Long, expense: Long) = listOf(TransactionType.INCOME to income, TransactionType.EXPENSE to expense).mapIndexed { index, (type, amount) ->
            TransactionDetail(Transaction(id = index.toLong() + 1, type = type, amount = amount, accountId = 1, categoryId = 1, transactionTime = 1),
                Account(id = 1, name = "账户", type = AccountType.WALLET), category = CategoryWithIcon(
                    Category(1, "分类", CategoryType.valueOf(type.name), 1), Icon(1, "test", "分类", "res://")))
        }
        coEvery { transactionRepository.getTransactionsBetween(januaryStart, januaryEnd, "CNY") } returns flowOf(rows(20000L, 12000L))
        coEvery { transactionRepository.getTransactionsBetween(februaryStart, februaryEnd, "CNY") } returns flowOf(rows(30000L, 10000L))
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)
        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()
            viewModel.selectRange(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29))
            testDispatcher.scheduler.advanceUntilIdle()
            val february = awaitItem() as AnalyticsUiState.Success
            val comparison = checkNotNull(february.comparison)
            assertEquals(LocalDate.of(2024, 1, 1), comparison.periodStart)
            assertEquals(LocalDate.of(2024, 1, 31), comparison.periodEnd)
            assertEquals(20000L, comparison.totalIncome)
            assertEquals(12000L, comparison.totalExpense)
            assertEquals(8000L, comparison.balance)
            assertEquals(30000L, february.totalIncome)
            assertEquals(10000L, february.totalExpense)
            viewModel.navigatePeriod(1)
            testDispatcher.scheduler.advanceUntilIdle()
            val march = awaitItem() as AnalyticsUiState.Success
            val previous = checkNotNull(march.comparison)
            assertEquals(LocalDate.of(2024, 2, 1), previous.periodStart)
            assertEquals(LocalDate.of(2024, 2, 29), previous.periodEnd)
            assertEquals(30000L, previous.totalIncome)
            assertEquals(10000L, previous.totalExpense)
        }
    }

    @Test
    fun allScopeIncludesEveryTransactionAndTracksDateRangeChanges() = runTest {
        val zone = ZoneId.systemDefault()
        val start = LocalDate.of(2021, 12, 31)
        val end = LocalDate.of(2026, 2, 3)
        fun entry(id: Long, date: LocalDate, type: TransactionType, amount: Long, deleted: Boolean = false) = TransactionDetail(
            transaction = Transaction(
                id = id, type = type, amount = amount, accountId = 1L, categoryId = 1L,
                transactionTime = date.atStartOfDay(zone).toInstant().toEpochMilli(), isDeleted = deleted,
            ),
            account = Account(id = 1L, name = "银行卡", type = AccountType.DEBIT),
            category = CategoryWithIcon(
                Category(id = 1L, name = "测试分类", type = CategoryType.EXPENSE, iconId = 1L),
                Icon(id = 1L, keyName = "food", displayName = "餐饮", iconUri = "res://"),
            ),
        )
        val transactions = MutableStateFlow(listOf(
            entry(1L, start, TransactionType.EXPENSE, 123L),
            entry(2L, end, TransactionType.INCOME, 10000L),
            entry(3L, end, TransactionType.TRANSFER, 500L),
            entry(4L, start.minusYears(1), TransactionType.EXPENSE, 999L, deleted = true),
            entry(5L, start.minusYears(2), TransactionType.EXPENSE, 300L).let {
                it.copy(transaction = it.transaction.copy(accountId = null, unassignedCurrency = "CNY"), account = null)
            },
        ))
        every { transactionRepository.getTransactionsBetween(Long.MIN_VALUE, Long.MAX_VALUE, "CNY") } returns transactions
        val dashboard = AnalyticsDashboardViewModel(transactionRepository, currencies, testDispatcher)
        val quickEntryDate = start.minusYears(2)
        dashboard.uiState.test {
            awaitItem()
            val state = awaitItem()
            assertTrue(state.transactions.any { it.id == 5L })
            assertEquals(300L, state.days[quickEntryDate]?.expense)
            cancelAndIgnoreRemainingEvents()
        }
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)
        viewModel.setTimeScope(AnalyticsTimeScope.ALL)
        viewModel.uiState.test {
            assertEquals(AnalyticsUiState.Loading, awaitItem())
            testDispatcher.scheduler.advanceUntilIdle()
            val all = awaitItem() as AnalyticsUiState.Success
            assertEquals(quickEntryDate, all.periodStart)
            assertEquals(end, all.periodEnd)
            assertEquals("2019-12-31 - 2026-02-03", all.periodDisplay)
            assertEquals(423L, all.totalExpense)
            assertEquals(10000L, all.totalIncome)
            assertEquals(9577L, all.balance)
            assertTrue(all.rankings.single().transactions.any { it.id == 5L })
            assertEquals(null, all.comparison)
            viewModel.navigatePeriod(1)
            testDispatcher.scheduler.advanceUntilIdle()
            expectNoEvents()
            transactions.value = emptyList()
            testDispatcher.scheduler.advanceUntilIdle()
            val empty = awaitItem() as AnalyticsUiState.Success
            assertEquals(LocalDate.now(), empty.periodStart)
            assertEquals(empty.periodStart, empty.periodEnd)
            assertEquals(0L, empty.balance)
            assertTrue(empty.rankings.isEmpty())
        }
        coVerify(exactly = 0) { transactionRepository.getAmountSum(any(), any(), any(), "CNY") }
    }

    @Test
    fun allScopeCustomRangeUsesInclusiveBoundariesAndSurvivesEmptyResults() = runTest {
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), "CNY") } returns flowOf(emptyList())
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)
        viewModel.setTimeScope(AnalyticsTimeScope.ALL)
        val start = LocalDate.of(2026, 11, 12)
        val end = LocalDate.of(2026, 11, 14)
        val zone = ZoneId.systemDefault()
        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()
            viewModel.selectRange(start, end)
            testDispatcher.scheduler.advanceUntilIdle()
            val selected = awaitItem() as AnalyticsUiState.Success
            assertEquals(AnalyticsTimeScope.ALL, selected.timeScope)
            assertEquals(start, selected.periodStart)
            assertEquals(end, selected.periodEnd)
            assertEquals(0L, selected.balance)
            coVerify {
                transactionRepository.getTransactionsBetween(
                    start.atStartOfDay(zone).toInstant().toEpochMilli(),
                    end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1, "CNY")
            }
            viewModel.setTimeScope(AnalyticsTimeScope.ALL)
            testDispatcher.scheduler.advanceUntilIdle()
            val reset = awaitItem() as AnalyticsUiState.Success
            assertEquals(LocalDate.now(), reset.periodStart)
            assertEquals(reset.periodStart, reset.periodEnd)
            coVerify(exactly = 2) { transactionRepository.getTransactionsBetween(Long.MIN_VALUE, Long.MAX_VALUE, "CNY") }
        }
    }

    @Test
    fun currencySwitchUpdatesCurrentPeriodComparisonAndAllTimeQueries() = runTest {
        coEvery { transactionRepository.getAmountSum(any(), any(), any(), any()) } returns flowOf(0L)
        coEvery { transactionRepository.getTransactionsBetween(any(), any(), any()) } returns flowOf(emptyList())
        viewModel = AnalyticsViewModel(transactionRepository, testDispatcher, currencies)
        viewModel.uiState.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()
            awaitItem()
            currencySelection.value = CurrencySelection("USD")
            testDispatcher.scheduler.advanceUntilIdle()
            val state = awaitItem() as AnalyticsUiState.Success
            assertEquals("USD", state.currency)
            val zone = ZoneId.systemDefault()
            val comparison = checkNotNull(state.comparison)
            val previousStart = comparison.periodStart.atStartOfDay(zone).toInstant().toEpochMilli()
            val previousEnd = comparison.periodEnd.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            coVerify { transactionRepository.getTransactionsBetween(previousStart, previousEnd, "USD") }
            viewModel.setTimeScope(AnalyticsTimeScope.ALL)
            testDispatcher.scheduler.advanceUntilIdle()
            assertEquals("USD", (awaitItem() as AnalyticsUiState.Success).currency)
            coVerify { transactionRepository.getTransactionsBetween(Long.MIN_VALUE, Long.MAX_VALUE, "USD") }
        }
    }

}
