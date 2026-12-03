package cn.turingzy.ledger.data.repository.currency

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.model.transaction.CurrencySnapshot
import cn.turingzy.ledger.model.transaction.Transaction
import cn.turingzy.ledger.model.transaction.TransactionDetail
import cn.turingzy.ledger.model.transaction.TransactionType
import cn.turingzy.ledger.model.currency.convertCents
import cn.turingzy.ledger.model.currency.CurrencyAmountOverride
import cn.turingzy.ledger.model.settings.supportedCurrencyCodes
import androidx.room.withTransaction
import cn.turingzy.ledger.data.database.LedgerDatabase
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * 货币估值计算与转换服务。
 *
 * 负责在主币种变化或多币种交易/转账发生时，计算并持久化对应的基准金额、汇率快照及转账目标金额。
 *
 * @property database 账本本地数据库
 * @property rates 汇率数据仓库，用于获取各币种对主币种的汇率报价
 */
@Singleton
class MoneyValuation @Inject constructor(private val database: LedgerDatabase, private val rates: ExchangeRateRepository) {
    /**
     * 对单个交易进行货币估值并生成或更新其基准金额与货币快照。
     *
     * 支持用户手动指定的币种金额覆盖，以及跨币种转账时的转入金额换算。
     *
     * @param value 原始交易数据
     * @param sourceCurrency 交易录入时的原币种
     * @param target 转账目标账户（转账类型时必填，其它类型为 null）
     * @param primary 当前主币种代码
     * @param amountOverride 可选的手动币种金额覆盖
     * @return 填充了估值信息、币种快照及转账折算信息的交易对象
     */
    suspend fun transaction(
        value: Transaction,
        sourceCurrency: String,
        target: Account?,
        primary: String,
        amountOverride: CurrencyAmountOverride? = null,
    ): Transaction {
        val date = Instant.ofEpochMilli(value.transactionTime).atZone(ZoneId.systemDefault()).toLocalDate()
        val snapshots = value.currencySnapshots.toMutableList()
        if (value.baseCurrency != null && value.baseAmount != null && snapshots.none { it.currency == value.baseCurrency }) {
            val rate = value.baseRate ?: java.math.BigDecimal.valueOf(value.baseAmount).divide(java.math.BigDecimal.valueOf(value.amount), 18, java.math.RoundingMode.HALF_UP).toPlainString()
            snapshots += CurrencySnapshot(value.baseCurrency, value.baseAmount, rate, value.baseRateDate ?: date.toString())
        }
        if (amountOverride != null) {
            require(amountOverride.currency in supportedCurrencyCodes && amountOverride.currency != sourceCurrency)
            val rate = amountOverride.rateFor(value.amount)
            snapshots.removeAll { it.currency == amountOverride.currency }
            snapshots += CurrencySnapshot(amountOverride.currency, amountOverride.amount, rate, date.toString())
        }
        val snapshot = snapshots.firstOrNull { it.currency == primary } ?: rates.quote(sourceCurrency, primary, date).let { quote ->
            CurrencySnapshot(primary, convertCents(value.amount, quote.rate), quote.rate, quote.date).also { snapshots += it }
        }
        val transferred = if (value.type != TransactionType.TRANSFER) null
            else value.toAmount ?: rates.quote(sourceCurrency, requireNotNull(target).currency, date).let { convertCents(value.amount, it.rate) }
        require(transferred == null || transferred > 0L && (target?.currency != sourceCurrency || transferred == value.amount)) { "转入金额必须大于零" }
        return value.copy(
            unassignedCurrency = sourceCurrency.takeIf { value.accountId == null },
            baseCurrency = primary,
            baseAmount = snapshot.amount,
            baseRate = snapshot.rate,
            baseRateDate = snapshot.date,
            currencySnapshots = snapshots,
            toAmount = transferred,
            transferRate = if (transferred != null) java.math.BigDecimal.valueOf(transferred)
                .divide(java.math.BigDecimal.valueOf(value.amount), 18, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() else null,
        )
    }

    /**
     * 批量评估并补齐交易列表的基准币种估值。
     *
     * 针对缺少当前主币种快照或转入金额的交易，预拉取所需汇率并批量更新数据库。
     *
     * @param entries 包含交易详情和账户信息的列表
     * @param primary 当前主币种代码
     * @return 估值计算更新后的交易详情列表
     */
    suspend fun transactions(entries: List<TransactionDetail>, primary: String): List<TransactionDetail> {
        val pending = entries.filter { it.transaction.baseCurrency != primary || it.transaction.baseAmount == null || it.transaction.currencySnapshots.none { snapshot -> snapshot.currency == primary } ||
            it.transaction.type == TransactionType.TRANSFER && it.transaction.toAmount == null }
        if (pending.isEmpty()) return entries
        val zone = ZoneId.systemDefault()
        if (pending.any { (it.originalCurrency != primary && it.transaction.currencySnapshots.none { snapshot -> snapshot.currency == primary }) || it.transaction.type == TransactionType.TRANSFER && it.toAccount?.currency != it.originalCurrency }) rates.prepare(pending.map { Instant.ofEpochMilli(it.transaction.transactionTime).atZone(zone).toLocalDate() }.toSet(),
            (pending.map { it.originalCurrency } + pending.mapNotNull { it.toAccount?.currency } + primary).toSet())
        val pendingIds = pending.map { it.transaction.id }.toSet()
        val changes = mutableListOf<Transaction>()
        var failure: Exception? = null
        val valued = entries.map { entry ->
            if (entry.transaction.id !in pendingIds) return@map entry
            try {
                val updated = transaction(entry.transaction, entry.originalCurrency, entry.toAccount, primary)
                changes += updated
                entry.copy(transaction = updated)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { failure = error; entry }
        }
        failure?.let { Timber.w(it, "Some transactions need an exchange rate") }
        if (changes.isNotEmpty()) database.withTransaction {
            changes.forEach { updated ->
                val current = database.transactionDao().getTransactionByIdOnce(updated.id) ?: return@forEach
                if (current.amount != updated.amount || current.transactionTime != updated.transactionTime || current.accountId != updated.accountId ||
                    current.toAccountId != updated.toAccountId || current.type != updated.type) return@forEach
                val existing = Json.decodeFromString<List<CurrencySnapshot>>(current.currencySnapshots)
                val merged = (existing + updated.currencySnapshots).distinctBy { it.currency }
                val snapshot = merged.first { it.currency == primary }
                database.transactionDao().updateValuation(updated.id, updated.amount, updated.transactionTime,
                    snapshot.amount, primary, snapshot.rate, snapshot.date, updated.toAmount, updated.transferRate, Json.encodeToString(merged))
            }
        }
        return valued
    }

    /**
     * 评估账户列表在指定主币种下的基准余额。
     *
     * 针对当前余额非零的账户拉取当日汇率折算基准余额，并持久化更新到数据库中。
     *
     * @param entries 账户及其卡片模板信息列表
     * @param primary 当前主币种代码
     * @return 更新了基准余额与估值状态的账户列表
     */
    suspend fun accounts(entries: List<AccountWithTemplate>, primary: String): List<AccountWithTemplate> {
        val today = LocalDate.now()
        if (entries.any { it.account.currentBalance != 0L && it.account.currency != primary }) rates.prepare(setOf(today), (entries.filter { it.account.currentBalance != 0L }.map { it.account.currency } + primary).toSet())
        return entries.map { entry ->
            val account = entry.account
            try {
                if (account.currentBalance == 0L) {
                    val zero = account.copy(baseBalance = 0L, baseCurrency = primary,
                        baseRate = if (account.currency == primary) "1" else null, baseRateDate = today.toString())
                    if (zero != account) database.accountDao().updateValuation(account.id, 0L, 0L, primary, zero.baseRate, today.toString())
                    return@map entry.copy(account = zero)
                }
                val quote = rates.quote(account.currency, primary, today)
                val balance = convertCents(account.currentBalance, quote.rate)
                val valued = account.copy(baseBalance = balance, baseCurrency = primary, baseRate = quote.rate, baseRateDate = quote.date)
                if (valued != account) database.accountDao().updateValuation(account.id, account.currentBalance, balance, primary, quote.rate, quote.date)
                entry.copy(account = valued)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                Timber.w(error, "Account %s needs an exchange rate", account.id)
                entry.copy(account = account.copy(baseBalance = null, baseCurrency = primary))
            }
        }
    }
}
