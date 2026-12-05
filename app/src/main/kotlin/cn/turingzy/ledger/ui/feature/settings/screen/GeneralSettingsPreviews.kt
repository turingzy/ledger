package cn.turingzy.ledger.ui.feature.settings.screen

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import cn.turingzy.ledger.model.settings.AppPreferences
import cn.turingzy.ledger.ui.theme.LedgerTheme

@Preview(name = "General Settings Light", showBackground = true, showSystemUi = true, widthDp = 420, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "General Settings Dark", showBackground = true, showSystemUi = true, widthDp = 420, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GeneralSettingsPreview() {
    LedgerTheme {
        GeneralSettingsContent(
            draft = AppPreferences(primaryCurrency = "CNY"), busy = false, message = null,
            onPreferencesChange = {}, onBack = {}, onOptionsChange = {},
        )
    }
}
