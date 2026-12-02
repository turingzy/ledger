package cn.turingzy.ledger.ui.feature.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.ui.AppStateViewModel
import cn.turingzy.ledger.ui.component.base.SectionHeaderBase
import cn.turingzy.ledger.ui.component.base.SectionHeaderVariantBase
import cn.turingzy.ledger.ui.component.base.StatusMessageBase
import cn.turingzy.ledger.ui.component.input.GeneralPreferencesForm
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.theme.LedgerStyle

/** 展示常规偏好，并在语言或主题选中时保存。 */
@Composable
internal fun GeneralSettingsScreen(onBack: () -> Unit, viewModel: AppStateViewModel) {
    val settings by viewModel.preferences.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val draft = settings ?: return
    GeneralSettingsContent(
        draft = draft, busy = busy, message = message, onBack = onBack,
        onPreferencesChange = { if (it != draft) viewModel.save(it) },
    )
}

/** 常规设置保留只读的汇总币种，方便查看账本的统计口径。 */
@Composable
internal fun GeneralSettingsContent(
    draft: AppPreferences,
    busy: Boolean,
    message: String?,
    onPreferencesChange: (AppPreferences) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubpageScaffold(title = stringResource(R.string.general_settings), onBack = onBack, modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().settingsPageScroll(),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.medium),
        ) {
            SectionHeaderBase(stringResource(R.string.basic_preferences), variant = SectionHeaderVariantBase.Supporting)
            GeneralPreferencesForm(draft, onPreferencesChange, !busy)
            message?.let { StatusMessageBase(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
