package cn.turingzy.ledger.ui.feature.wallet.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import cn.turingzy.ledger.data.repository.account.AccountRepository
import cn.turingzy.ledger.data.repository.transaction.TransactionRepository
import cn.turingzy.ledger.di.Dispatcher
import cn.turingzy.ledger.di.LedgerDispatchers
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.transaction.DateFilterType
import cn.turingzy.ledger.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** 账户子页在后台根据所选周期整理原币流水并回算余额。 */
@HiltViewModel
internal class AccountActivityViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val accounts: AccountRepository,
    transactions: TransactionRepository,
    @Dispatcher(LedgerDispatchers.Default) dispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val id = savedState.toRoute<Route.WalletAccount>().accountId
    private val period = savedState.getStateFlow("accountActivityPeriod", DateFilterType.MONTH)
    private val anchor = savedState.getStateFlow("accountActivityAnchor", LocalDate.now().toEpochDay())

    /** 结果携带对应的周期，确保切换期间日期、图表与交易列表来自同一次计算。 */
    val state = combine(
        accounts.getAccountDetails(id), transactions.getTransactionsByAccount(id), period, anchor,
    ) { account, rows, type, epochDay ->
        val rowAccount = rows.firstOrNull()?.let { if (it.transaction.accountId == id) it.account else it.toAccount }
        // 同一次 Room 查询中的账户余额和流水属于同一个数据库快照。
        val snapshot = account?.let { rowAccount ?: it.account }
        val zone = ZoneId.systemDefault()
        val date = LocalDate.ofEpochDay(epochDay)
        val activity = snapshot?.let { accountPeriodActivity(it, rows, type, date, LocalDate.now(zone), zone) }
        AccountActivityState(account?.account, type, date, activity)
    }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 等待详情保存完成，让页面在失败时保留草稿。 */
    suspend fun saveDetails(account: Account, cardNumberChanged: Boolean) =
        accounts.updateAccountDetails(account, cardNumberChanged)

    /** 即时保存计入总资产的设置。 */
    suspend fun setIncludedInTotal(included: Boolean) = accounts.setAccountIncludedInTotal(id, included)

    /** 软删除当前账户，保留与该账户关联的历史流水。 */
    suspend fun deleteAccount() = accounts.deleteAccount(id)

    /** 切换月视图或年视图，保留日期锚点。 */
    fun selectPeriod(type: DateFilterType) {
        savedState["accountActivityPeriod"] = type
    }

    /** 按当前周期移动日期锚点，连续点击基于最新一次选择。 */
    fun stepPeriod(step: Long) {
        val date = LocalDate.ofEpochDay(anchor.value)
        val next = if (period.value == DateFilterType.YEAR) date.plusYears(step) else date.plusMonths(step)
        savedState["accountActivityAnchor"] = next.toEpochDay()
    }

    /** 确认日期选择，选择年份时保留锚点所在月份。 */
    fun selectDate(selected: LocalDate) {
        val date = if (period.value == DateFilterType.YEAR) LocalDate.ofEpochDay(anchor.value).withYear(selected.year) else selected
        savedState["accountActivityAnchor"] = date.toEpochDay()
    }
}

/** 已加载的账户子页数据，账户为空时由页面显示不可用状态。 */
internal data class AccountActivityState(
    val account: Account?,
    val period: DateFilterType,
    val date: LocalDate,
    val activity: AccountPeriodActivity?,
)
