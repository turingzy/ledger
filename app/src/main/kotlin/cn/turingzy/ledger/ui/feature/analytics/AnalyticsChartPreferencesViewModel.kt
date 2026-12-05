package cn.turingzy.ledger.ui.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.turingzy.ledger.data.repository.settings.AppPreferencesRepository
import cn.turingzy.ledger.model.settings.AnalyticsChart
import cn.turingzy.ledger.model.settings.AnalyticsChartPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/** 统计页和统计设置页通过同一份本地偏好同步卡片配置。 */
@HiltViewModel
class AnalyticsChartPreferencesViewModel @Inject constructor(
    private val repository: AppPreferencesRepository,
) : ViewModel() {
    internal val preferences = repository.preferences.map { it.analyticsCharts }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val writeFailed = MutableStateFlow(false)
    internal val saveFailed = writeFailed.asStateFlow()

    /** 独立更新图表开关，让同时提交的排序仍可保留。 */
    internal fun setVisible(chart: AnalyticsChart, visible: Boolean) = save {
        it.copy(hidden = if (visible) it.hidden - chart else it.hidden + chart)
    }

    /** 保存拖动完成后的顺序，包括当前隐藏的图表。 */
    internal fun reorder(order: List<AnalyticsChart>) = save { it.copy(order = order) }

    /** 清除已展示的保存错误。 */
    internal fun dismissError() {
        writeFailed.value = false
    }

    /** 由 DataStore 串行写入并向页面报告存储错误。 */
    private fun save(update: (AnalyticsChartPreferences) -> AnalyticsChartPreferences) {
        viewModelScope.launch {
            try {
                repository.updateAnalyticsCharts(update)
            } catch (error: IOException) {
                Timber.e(error, "Unable to save analytics chart preferences")
                writeFailed.value = true
            }
        }
    }
}
