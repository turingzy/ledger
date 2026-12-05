package cn.turingzy.ledger.ui.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.turingzy.ledger.data.repository.settings.AppPreferencesRepository
import cn.turingzy.ledger.model.settings.WalletAccountPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/** 保存钱包设置，钱包与记账表单由应用偏好流同步更新。 */
@HiltViewModel
internal class WalletSettingsViewModel @Inject constructor(
    private val repository: AppPreferencesRepository,
) : ViewModel() {
    private val writeFailed = MutableStateFlow(false)
    val saveFailed = writeFailed.asStateFlow()

    /** 保存钱包和记账选择器共同使用的账户顺序。 */
    fun reorder(order: List<Long>) = save { it.copy(order = order) }

    /** 设置新增支出默认使用的账户，空值代表不预选。 */
    fun setExpenseAccount(id: Long?) = save { it.copy(expenseAccountId = id) }

    /** 设置新增收入默认使用的账户，空值代表不预选。 */
    fun setIncomeAccount(id: Long?) = save { it.copy(incomeAccountId = id) }

    /** 清除已展示的保存错误。 */
    fun dismissError() {
        writeFailed.value = false
    }

    /** 每次只修改对应的偏好字段，避免连续操作覆盖其他设置。 */
    private fun save(update: (WalletAccountPreferences) -> WalletAccountPreferences) {
        viewModelScope.launch {
            try {
                repository.updateWalletAccounts(update)
            } catch (error: IOException) {
                Timber.e(error, "Unable to save wallet account preferences")
                writeFailed.value = true
            }
        }
    }
}
