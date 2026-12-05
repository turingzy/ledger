package cn.turingzy.ledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.turingzy.ledger.data.repository.account.AccountRepository
import cn.turingzy.ledger.data.repository.currency.ExchangeRateRepository
import cn.turingzy.ledger.data.repository.settings.AppPreferencesRepository
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.GeneralOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/** 管理首次初始化、常规偏好保存和前台汇率更新。 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AppStateViewModel @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val accountsRepository: AccountRepository,
    private val rates: ExchangeRateRepository,
) : ViewModel() {
    private val initializationAttempt = MutableStateFlow(0)
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    /** 读取偏好与确认状态，读取失败时在启动页提供重试。 */
    val preferences = initializationAttempt.flatMapLatest {
        preferencesRepository.preferences.map<AppPreferences, AppPreferences?> { it }.catch { error ->
            if (error is CancellationException) throw error
            Timber.e(error, "Unable to load ledger preferences")
            _message.value = error.message ?: "操作失败，请重试"
            emit(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private var saving = false
    private var foregroundRefresh: Job? = null

    /** 重试读取和初始化偏好。 */
    fun retryInitialization() {
        _message.value = null
        initializationAttempt.value++
    }

    /** 确认后一起保存语言、主题和固定的汇总币种。 */
    fun completeSetup(value: AppPreferences) = persist { preferencesRepository.completeSetup(value) }

    /** 常规设置即时保存，切换主题时维持现有的过渡效果。 */
    fun save(value: AppPreferences) {
        val current = preferences.value
        val themeOnly = current != null && current.theme != value.theme && current.copy(theme = value.theme) == value
        persist(showBusy = !themeOnly) { preferencesRepository.save(value) }
    }

    /** 即时保存独立选项，让快速连续修改可以依次写入。 */
    internal fun updateGeneralOptions(update: (GeneralOptions) -> GeneralOptions) {
        _message.value = null
        viewModelScope.launch { reportSaveFailure { preferencesRepository.updateGeneralOptions(update) } }
    }

    private fun persist(showBusy: Boolean = true, action: suspend () -> Unit) {
        if (saving) return
        saving = true
        _busy.value = showBusy
        _message.value = null
        viewModelScope.launch {
            try {
                reportSaveFailure(action)
            } finally {
                saving = false
                _busy.value = false
            }
        }
    }

    /** 使用原有消息区反馈写入错误，保留协程取消。 */
    private suspend fun reportSaveFailure(action: suspend () -> Unit) {
        try {
            action()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.e(error, "Unable to save ledger preferences")
            _message.value = error.message ?: "操作失败，请重试"
        }
    }

    /** 在前台维护当前余额所需的汇率，失败时保留本地报价。 */
    fun refreshRates() {
        if (foregroundRefresh?.isActive == true) return
        foregroundRefresh = viewModelScope.launch {
            try {
                val settings = preferencesRepository.preferences.first()
                val currencies = accountsRepository.getAccountsStream().first()
                    .map { it.account.currency }.toSet() + settings.primaryCurrency
                if (currencies.size > 1) rates.prepare(setOf(LocalDate.now()), currencies, refresh = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Unable to refresh exchange rates in foreground")
            }
        }
    }
}
