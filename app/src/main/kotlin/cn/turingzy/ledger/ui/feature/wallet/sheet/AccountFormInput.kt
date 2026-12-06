package cn.turingzy.ledger.ui.feature.wallet.sheet

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountType
import cn.turingzy.ledger.model.account.BankCardDetails
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.isBankCard
import cn.turingzy.ledger.util.AmountFormatter
import java.util.Currency
import java.util.Locale

/**
 * 平台支持的全部可用币种代码列表，按字母升序排序。
 */
internal val accountCurrencyOptions: List<String> by lazy {
    Currency.getAvailableCurrencies().map { it.currencyCode }.sorted()
}

/**
 * 平台支持的全部可用币种代码集合，用于快速校验合法性。
 */
internal val accountCurrencyCodes: Set<String> by lazy {
    accountCurrencyOptions.toSet()
}

private const val AccountNameMaxLength = 10
internal const val AccountCardNumberMaxLength = 19

/** 按 Unicode 字符限制账户名，避免截断代理对。 */
internal fun String.limitAccountName(): String =
    substring(0, offsetByCodePoints(0, minOf(codePointCount(0, length), AccountNameMaxLength)))

/**
 * 账户编辑/新增表单输入状态数据类。
 *
 * 封装各字段的原始输入值并提供校验与转换逻辑。
 *
 * @property name 输入的账户名称
 * @property type 选中的账户类型（储蓄卡、信用卡、数字钱包）
 * @property balance 输入的初始余额字符串
 * @property cardNumber 输入的银行卡号或尾号字符串
 * @property currency 选中的币种代码（如 "CNY"）
 * @property templateId 选中的卡面模板 ID
 * @property includeInTotal 是否计入总资产
 */
internal data class AccountFormInput(
    val name: String = "",
    val type: AccountType = AccountType.DEBIT,
    val balance: String = "",
    val cardNumber: String = "",
    val currency: String = "CNY",
    val templateId: Long? = null,
    val includeInTotal: Boolean = true,
) {
    /** 账户名去掉首尾空白后须包含 1 至 10 个字符。 */
    val nameValid: Boolean
        get() = name.trim().let { it.codePointCount(0, it.length) in 1..AccountNameMaxLength }

    /** 将输入的余额文本解析为分单位金额；为空时默认为 0，格式不合法时返回 null */
    val balanceCents: Long?
        get() = if (balance.isBlank()) 0L else AmountFormatter.parseToCents(balance)

    /** 规范化后的大写币种代码 */
    val currencyCode: String
        get() = currency.trim().uppercase(Locale.ROOT)

    /** 当前账户类型是否显示银行卡字段。 */
    val isBankCard: Boolean
        get() = type.isBankCard

    /** 去除空白字符后的卡号字符串；不需要卡号时返回 null */
    val normalizedCardNumber: String?
        get() = if (isBankCard) cardNumber.filterNot { it.isWhitespace() || it == '-' }.ifBlank { null } else null

    /** 卡号可留空，填写时须为 13 至 19 位数字。 */
    val cardNumberValid: Boolean
        get() = normalizedCardNumber?.let { number ->
            number.length in 13..AccountCardNumberMaxLength && number.all { it in '0'..'9' }
        } ?: true

    /**
     * 校验当前输入并构建新的 [Account] 对象；校验失败时返回 null。
     *
     * @param templates 用于校验 templateId 的卡面模板列表
     * @return 构建成功的新账户对象，或 null
     */
    fun toAccountOrNull(templates: List<CardTemplate>): Account? {
        if (!nameValid || currencyCode !in accountCurrencyCodes || !cardNumberValid) return null
        if (templateId != null && templates.none { it.id == templateId && !it.isDeleted }) return null
        val initialBalance = balanceCents ?: return null
        val number = normalizedCardNumber
        return Account(
            name = name.trim(),
            type = type,
            initialBalance = initialBalance,
            currentBalance = initialBalance,
            currency = currencyCode,
            templateId = templateId,
            cardNumber = number?.takeLast(4),
            cardDetails = number?.let { BankCardDetails(number = it) },
            includeInTotal = includeInTotal,
        )
    }

    /**
     * 校验当前输入并基于原账户生成更新后的 [Account] 对象；校验失败时返回 null。
     *
     * @param original 原账户对象
     * @param templates 用于校验 templateId 的卡面模板列表
     * @return 更新后的账户对象，或 null
     */
    fun toUpdatedAccountOrNull(original: Account, templates: List<CardTemplate>): Account? {
        val newTemplateId = templateId.takeUnless { it == original.templateId }
        if (newTemplateId != null && templates.none { it.id == newTemplateId && !it.isDeleted }) return null
        val editedName = name.trim()
        val nameChanged = editedName != original.name.trim()
        if (nameChanged && !nameValid) return null
        val number = normalizedCardNumber
        val oldNumber = (original.cardDetails?.number ?: original.cardNumber).orEmpty()
            .filter { it in '0'..'9' }.ifEmpty { null }
        val numberChanged = number != oldNumber
        if (numberChanged && !cardNumberValid) return null
        val cardDetails = when {
            !isBankCard -> null
            !numberChanged -> original.cardDetails
            else -> BankCardDetails(number, original.cardDetails?.securityCode)
                .takeIf { it.number != null || it.securityCode != null }
        }
        return original.copy(
            name = if (nameChanged) editedName else original.name,
            type = type,
            templateId = templateId,
            cardNumber = if (isBankCard && !numberChanged) original.cardNumber else number?.takeLast(4),
            cardDetails = cardDetails,
            includeInTotal = includeInTotal,
        )
    }
}
