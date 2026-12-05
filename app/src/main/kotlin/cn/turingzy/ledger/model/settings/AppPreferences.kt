package cn.turingzy.ledger.model.settings

import java.util.Currency
import java.util.Locale

/**
 * 应用全局偏好设置模型。
 *
 * 存储用户对界面语言、主题模式以及主币种的偏好选择。
 *
 * @property language 界面语言选项（如 "system"、"zh"、"en"）
 * @property theme 主题外观模式（如 "system"、"light"、"dark"）
 * @property primaryCurrency 汇总币种代码，符合 ISO 4217
 * @property reportingCurrencyConfirmed 本地账本是否已固定汇总币种，此状态由 DataStore 读取
 * @property reportingCurrencySuggestion 首次确认时预选的币种，缺少地区时可以为空
 * @property analyticsCharts 统计图表偏好，旧备份缺少此字段时保留本地设置
 * @property walletAccounts 绑定当前账本账户 ID 的钱包偏好
 * @property generalOptions 常规显示和交互偏好，空值表示旧备份尚无这些设置
 */
@kotlinx.serialization.Serializable
data class AppPreferences(
    val language: String = "system",
    val theme: String = "light",
    val primaryCurrency: String = defaultPrimaryCurrency(),
    @kotlinx.serialization.Transient val reportingCurrencyConfirmed: Boolean = false,
    @kotlinx.serialization.Transient val reportingCurrencySuggestion: String? = null,
    val analyticsCharts: AnalyticsChartPreferences? = null,
    val walletAccounts: WalletAccountPreferences? = null,
    val generalOptions: GeneralOptions? = null,
)

/**
 * 应用支持的有效法定货币代码集合。
 *
 * 惰性初始化，基于 JVM 可用货币列表过滤出有效币种。
 */
val supportedCurrencyCodes: Set<String> by lazy {
    Currency.getAvailableCurrencies().filter { it.defaultFractionDigits >= 0 }.map { it.currencyCode }.toSet()
}

/**
 * 首次初始化可选的汇总币种。参考 Google Wallet 支持付款方式的地区及其日常支付币种，另保留人民币。
 * https://support.google.com/wallet/answer/12059326
 */
internal val reportingCurrencyCodes: Set<String> by lazy {
    setOf(
        "AED", "ALL", "AMD", "ARS", "AUD", "AZN", "BAM", "BBD", "BDT", "BHD", "BMD",
        "BRL", "BSD", "BWP", "CAD", "CHF", "CLP", "CNY", "COP", "CRC", "CZK", "DKK",
        "DOP", "EUR", "GBP", "GEL", "GIP", "GTQ", "HKD", "HNL", "HUF", "ILS", "ISK",
        "JMD", "JOD", "JPY", "KGS", "KHR", "KWD", "KYD", "KZT", "LBP", "LKR", "MAD",
        "MDL", "MKD", "MNT", "MOP", "MUR", "MXN", "MYR", "NGN", "NIO", "NOK", "NZD",
        "OMR", "PAB", "PEN", "PHP", "PKR", "PLN", "PYG", "QAR", "RON", "RSD", "SAR",
        "SCR", "SEK", "SGD", "THB", "TJS", "TTD", "TWD", "UAH", "USD", "UYU", "UZS",
        "VND", "ZAR",
    ).intersect(supportedCurrencyCodes)
}

/**
 * 根据语言环境推导默认的主货币代码。
 *
 * 尝试通过 [Locale.getDefault] 获取地区对应货币，若无法获取或不在支持列表中则回退为 "USD"。
 *
 * @param locale 目标语言环境，默认为当前系统的 [Locale.getDefault]
 * @return 3 位大写货币代码（如 "CNY"、"USD"）
 */
fun defaultPrimaryCurrency(locale: Locale = Locale.getDefault()): String = currencyForLocale(locale) ?: "USD"

/** 根据地区预选币种。没有地区时，留给用户明确选择。 */
fun currencyForLocale(locale: Locale): String? = if (locale.country.isBlank()) null
    else runCatching { Currency.getInstance(locale)?.currencyCode }
        .getOrNull()?.takeIf { it in supportedCurrencyCodes }
