package cn.turingzy.ledger.ui.component.biz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import cn.turingzy.ledger.R
import cn.turingzy.ledger.ui.component.base.ActionButtonBase
import cn.turingzy.ledger.ui.component.base.ButtonVariantBase
import cn.turingzy.ledger.ui.component.base.StatusMessageBase
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.util.AmountFormatter
import cn.turingzy.ledger.model.settings.supportedCurrencyCodes
import java.util.Currency
import java.util.Locale

/**
 * 提供当前应用全局主货币代码的 [androidx.compose.runtime.CompositionLocal]，默认值为 "CNY"。
 */
internal val LocalCurrencyBiz = staticCompositionLocalOf { "CNY" }

/** 提示汇总暂时无法折算，钱包可直接重试查询。 */
@Composable
internal fun MissingExchangeRateNoticeBiz(
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
    onRetry: (() -> Unit)? = null,
) {
    Column(modifier) {
        StatusMessageBase(stringResource(R.string.ui_missing_exchange_rate_summary), color = LedgerStyle.colors.warning)
        if (onRetry != null) ActionButtonBase(onClick = onRetry, enabled = !refreshing, variant = ButtonVariantBase.Text) {
            Text(stringResource(if (refreshing) R.string.ui_checking_exchange_rates else R.string.ui_retry))
        }
    }
}

/**
 * 获取指定货币代码对应的显示符号。
 *
 * 常用货币（如 CNY、USD）使用标准符号；对于其他支持的货币，获取其 Locale.US 符号；
 * 若符号与货币代码相同或为不支持的货币，则追加空格后缀以保持文本间距。
 *
 * @param currency 货币代码（如 "CNY"、"USD"）。
 * @return 对应的货币符号字符串。
 */
internal fun currencySymbolBiz(currency: String): String = when (currency) {
    "CNY" -> "¥"
    "USD" -> "$"
    else -> if (currency in supportedCurrencyCodes) {
        Currency.getInstance(currency).getSymbol(Locale.US).let { if (it == currency) "$it " else it }
    } else "$currency "
}

/**
 * 格式化交易金额字符串。
 *
 * 当交易币种与主货币一致时，带货币符号前缀并启用千分位分隔符；当不一致时，带货币代码前缀。
 *
 * @param amount 以“分”为单位的金额数值。
 * @param currency 交易对应的货币代码。
 * @param primary 当前主货币代码。
 * @return 格式化后的交易金额字符串。
 */
internal fun transactionAmountBiz(amount: Long, currency: String, primary: String): String =
    if (currency == primary) AmountFormatter.formatCents(amount, true, currencySymbolBiz(currency))
    else "$currency " + AmountFormatter.formatCents(amount)

/** Formats currency names in the active app language while keeping the ISO code as the selection key. */
@Composable
internal fun currencyOptionsBiz(codes: List<String>): List<Pair<String, String>> {
    val locale = if (LocalConfiguration.current.locales[0].language == "en") Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
    return remember(codes, locale) {
        codes.map { code ->
            val name = if (code in supportedCurrencyCodes) Currency.getInstance(code).getDisplayName(locale) else code
            code to if (name == code) code else "$name $code"
        }
    }
}
