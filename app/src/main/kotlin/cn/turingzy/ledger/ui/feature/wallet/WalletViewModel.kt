package cn.turingzy.ledger.ui.feature.wallet

import cn.turingzy.ledger.ui.feature.wallet.sheet.accountCurrencyCodes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.turingzy.ledger.data.repository.account.CardTemplateRepository
import cn.turingzy.ledger.data.repository.account.AccountRepository
import cn.turingzy.ledger.data.repository.currency.CurrencyRepository
import cn.turingzy.ledger.data.repository.currency.ExchangeRateRepository
import cn.turingzy.ledger.data.repository.transaction.TransactionRepository
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.data.repository.settings.SettingsDataRepository
import kotlinx.coroutines.flow.first
import cn.turingzy.ledger.model.currency.primaryAmount
import cn.turingzy.ledger.model.currency.primaryBalance
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.di.Dispatcher
import cn.turingzy.ledger.di.LedgerDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import java.time.LocalDate
import timber.log.Timber

/**
 * 钱包页面业务逻辑 ViewModel。
 *
 * 聚合账户、卡片模板、全量交易及币种汇率流，提供资产统计与账户增删改等管理能力。
 */
@HiltViewModel
class WalletViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val cardTemplateRepository: CardTemplateRepository,
    @Dispatcher(LedgerDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
    private val transactionRepository: TransactionRepository,
    private val currencies: CurrencyRepository,
    private val settingsDataRepository: SettingsDataRepository,
    private val rates: ExchangeRateRepository,
) : ViewModel() {

    init {
        viewModelScope.launch(defaultDispatcher) {
            accountCurrencyCodes
        }
    }

    /** 账户卡片就绪后即可显示，汇总另行等待交易数据。 */
    internal val accountCards = accountRepository.getAccountsStream(includeCardDetails = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** 账户表单直接使用卡面模板，不依赖汇总状态。 */
    internal val templates = cardTemplateRepository.getTemplatesStream()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** 汇总所需的账户、模板和交易均就绪后，提供完整的钱包数据。 */
    val uiState: StateFlow<WalletUiState> = combine(
        accountCards.filterNotNull(),
        templates.filterNotNull(),
        transactionRepository.getTransactionsBetween(Long.MIN_VALUE, Long.MAX_VALUE),
        currencies.selection,
    ) { accounts, templates, entries, selection ->
        val transactions = entries.filter { it.transaction.accountId != null }
        val currency = selection.currency
        val assetsAvailable = accounts.all { !it.account.includeInTotal || it.account.primaryBalance(currency) != null }
        val transactionsAvailable = transactions.all {
            it.transaction.type == TransactionType.TRANSFER || it.primaryAmount(currency) != null
        }
        WalletUiState.Success(
            amountsAvailable = assetsAvailable && transactionsAvailable,
            totals = walletCurrencyTotals(accounts, transactions, currency),
            accounts = accounts,
            templates = templates,
        )
    }.flowOn(defaultDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletUiState.Loading,
    )

    private val _refreshingRates = MutableStateFlow(false)
    val refreshingRates = _refreshingRates.asStateFlow()

    /** 钱包汇总缺汇率时重试当前报价，并让缺失的历史折算重新计算。 */
    fun retryExchangeRates() {
        val state = uiState.value as? WalletUiState.Success ?: return
        if (!_refreshingRates.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                val codes = state.accounts.map { it.account.currency }.toSet() + state.totals.currency
                rates.prepare(setOf(LocalDate.now()), codes, refresh = true)
                rates.invalidate()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Unable to refresh wallet exchange rates")
            } finally {
                _refreshingRates.value = false
            }
        }
    }

    /** 保存已通过表单校验的新账户和银行卡信息。 */
    suspend fun createAccount(account: Account) {
        accountWrites.withLock { accountRepository.createAccount(account) }
    }

    /** 创建卡面后等钱包模板列表刷新，确保新卡面可立即应用。 */
    suspend fun createCardFace(template: CardTemplate): Long? {
        val id = try {
            settingsDataRepository.saveTemplate(template.copy(id = 0L))
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return null
        }
        templates.filterNotNull().first { cards -> cards.any { it.id == id } }
        return id
    }

    /** 更新账户属性和银行卡信息，保留当前余额。 */
    fun updateAccountInfo(account: Account) = saveAccount { accountRepository.updateAccountInfo(account) }

    private val _accountSaveErrors = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val accountSaveErrors = _accountSaveErrors.asSharedFlow()
    private val accountWrites = Mutex()

    /** 将保存失败交给钱包页面显示，避免记录敏感表单内容。 */
    private fun saveAccount(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                accountWrites.withLock { action() }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _accountSaveErrors.emit(Unit)
            }
        }
    }

    /**
     * 删除指定账户。
     *
     * @param accountId 目标账户 ID
     */
    fun deleteAccount(accountId: Long) = saveAccount { accountRepository.deleteAccount(accountId) }
}
