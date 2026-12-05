package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.model.settings.GeneralOptions
import cn.turingzy.ledger.navigation.orderedTopLevelDestinations
import cn.turingzy.ledger.ui.AppStateViewModel
import cn.turingzy.ledger.ui.component.base.SectionHeaderBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderVariantBase
import cn.turingzy.ledger.ui.component.base.StatusMessageBase
import cn.turingzy.ledger.ui.component.base.ListRowBase
import cn.turingzy.ledger.ui.component.base.ListRowDividerBase
import cn.turingzy.ledger.ui.component.input.CompactSwitch
import cn.turingzy.ledger.ui.component.input.GeneralPreferencesForm
import cn.turingzy.ledger.ui.component.input.LockedReportingCurrency
import cn.turingzy.ledger.ui.component.input.PreferenceChoice
import cn.turingzy.ledger.ui.feature.settings.SettingsGroup
import cn.turingzy.ledger.ui.feature.settings.component.SettingsReorderGroup
import cn.turingzy.ledger.ui.feature.settings.component.SettingsInfoButton
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 展示常规设置并即时保存各项偏好。 */
@Composable
internal fun GeneralSettingsScreen(onBack: () -> Unit, viewModel: AppStateViewModel) {
    val settings by viewModel.preferences.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val draft = settings ?: return
    GeneralSettingsContent(
        draft = draft, busy = busy, message = message, onBack = onBack,
        onPreferencesChange = { if (it != draft) viewModel.save(it) },
        onOptionsChange = viewModel::updateGeneralOptions,
    )
}

/** 用独立分组展示外观、个性化和导航栏排序。 */
@Composable
internal fun GeneralSettingsContent(
    draft: AppPreferences,
    busy: Boolean,
    message: String?,
    onPreferencesChange: (AppPreferences) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOptionsChange: ((GeneralOptions) -> GeneralOptions) -> Unit,
) {
    SettingsSubpageScaffold(title = stringResource(R.string.general_settings), onBack = onBack, modifier = modifier) {
        val options = draft.generalOptions ?: GeneralOptions()
        val destinations = remember(options.navigationOrder) { orderedTopLevelDestinations(options.navigationOrder) }
        val destinationTitles = destinations.associateWith { stringResource(it.labelResource) }
        val scrollState = rememberScrollState()
        var viewportTop by remember { mutableFloatStateOf(0f) }
        Column(
            Modifier.fillMaxSize().onGloballyPositioned { viewportTop = it.positionInRoot().y }
                .settingsPageScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        ) {
            SectionHeaderBase(
                stringResource(R.string.general_appearance),
                variant = SectionHeaderVariantBase.Supporting,
            )
            GeneralPreferencesForm(draft, onPreferencesChange, enabled = !busy) {
                CashflowColorsPreference(options.swapIncomeExpenseColors) { swapped ->
                    onOptionsChange { it.copy(swapIncomeExpenseColors = swapped) }
                }
            }
            SectionHeaderBase(
                stringResource(R.string.general_personalization),
                variant = SectionHeaderVariantBase.Supporting,
            )
            PersonalizationPreferences(draft.primaryCurrency, options, onOptionsChange)
            SectionHeaderBase(
                stringResource(R.string.general_navigation_order),
                variant = SectionHeaderVariantBase.Supporting,
            )
            SettingsReorderGroup(
                items = destinations,
                title = destinationTitles::getValue,
                onReorder = { order -> onOptionsChange { it.copy(navigationOrder = order.map { destination -> destination.name }) } },
                saveFailed = message != null,
                scrollState = scrollState,
                viewportTop = viewportTop,
            )
            message?.let { StatusMessageBase(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** 在外观分组中切换收支配色。 */
@Composable
private fun CashflowColorsPreference(swapped: Boolean, onChange: (Boolean) -> Unit) {
    PreferenceChoice(
        title = stringResource(R.string.general_cashflow_colors),
        selected = swapped.toString(),
        options = listOf(
            "false" to stringResource(R.string.general_red_expense_green_income),
            "true" to stringResource(R.string.general_green_expense_red_income),
        ),
        selectedLabel = stringResource(if (swapped) R.string.general_green_red else R.string.general_red_green),
        menuWidth = 240.dp,
        horizontalPadding = LedgerStyle.spacing.rowHorizontal,
        onSelect = { onChange(it.toBoolean()) },
    )
}

/** 个性化分组展示汇总币种以及交互、记账开关。 */
@Composable
private fun PersonalizationPreferences(
    primaryCurrency: String,
    options: GeneralOptions,
    update: ((GeneralOptions) -> GeneralOptions) -> Unit,
) {
    SettingsGroup {
        LockedReportingCurrency(primaryCurrency)
        ListRowDividerBase()
        GeneralSwitchRow(stringResource(R.string.general_haptic_feedback), options.hapticFeedback) { enabled ->
            update { it.copy(hapticFeedback = enabled) }
        }
        ListRowDividerBase()
        GeneralSwitchRow(
            title = stringResource(R.string.general_copy_with_current_time),
            checked = options.copyWithCurrentTime,
            titleAccessory = {
                SettingsInfoButton(
                    title = stringResource(R.string.general_copy_time_info_title),
                    message = stringResource(R.string.general_copy_time_info_body),
                )
            },
        ) { enabled ->
            update { it.copy(copyWithCurrentTime = enabled) }
        }
    }
}

/** 为开关提供与左侧标题对应的无障碍名称。 */
@Composable
private fun GeneralSwitchRow(
    title: String,
    checked: Boolean,
    titleAccessory: (@Composable () -> Unit)? = null,
    onChange: (Boolean) -> Unit,
) {
    ListRowBase(
        headline = {
            if (titleAccessory == null) Text(title, style = MaterialTheme.typography.bodyLarge)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge)
                titleAccessory()
            }
        },
        contentPadding = PaddingValues(horizontal = LedgerStyle.spacing.rowHorizontal),
        trailing = {
            CompactSwitch(checked, onChange, Modifier.semantics { contentDescription = title })
        },
    )
}
