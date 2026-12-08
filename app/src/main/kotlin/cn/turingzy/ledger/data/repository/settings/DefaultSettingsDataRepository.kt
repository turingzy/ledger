package cn.turingzy.ledger.data.repository.settings

import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.data.repository.currency.MoneyValuation
import cn.turingzy.ledger.model.transfer.BillImportResult
import cn.turingzy.ledger.model.transfer.BillParseRule
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.transfer.ParseRule
import cn.turingzy.ledger.model.transaction.Transaction
import cn.turingzy.ledger.model.transaction.TransactionType
import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import cn.turingzy.ledger.data.transfer.BillFileCodec
import cn.turingzy.ledger.data.transfer.planBillImport
import cn.turingzy.ledger.data.transfer.readBytesLimited
import cn.turingzy.ledger.data.database.LedgerDatabase
import cn.turingzy.ledger.data.database.mapper.asEntity
import cn.turingzy.ledger.data.database.mapper.asExternalModel
import cn.turingzy.ledger.di.Dispatcher
import cn.turingzy.ledger.di.LedgerDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * [SettingsDataRepository] 的默认实现。
 *
 * 结合 Room 数据库、文件系统、偏好设置和多币种估值服务，
 * 负责系统默认规则填充、卡面模板图片管理、账单导出（CSV/Excel）、
 * 以及账单导入规划与执行。
 *
 * @param context 应用程序上下文
 * @param database 账本本地数据库
 * @param preferences 用户偏好设置仓库
 * @param valuation 货币估值计算服务
 * @param ioDispatcher 用于执行 IO、编解码与数据库操作的协程调度器
 */
@Singleton
class DefaultSettingsDataRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: LedgerDatabase,
    private val preferences: AppPreferencesRepository,
    private val valuation: MoneyValuation,
    @param:Dispatcher(LedgerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : SettingsDataRepository {
    private val json = Json { encodeDefaults = true }

    /**
     * 若数据库中尚无任何导入规则，则在事务中插入内置的默认账单解析规则。
     */
    override suspend fun ensureDefaultRules() = withContext(ioDispatcher) {
        database.withTransaction {
            if (database.parseRuleDao().hasStoredRules()) return@withTransaction
            BillParseRule.defaults().forEach { rule ->
                database.parseRuleDao().insertRule(ParseRule(name = rule.name, startRow = rule.startRow.toInt(),
                    mappingConfig = json.encodeToString(rule), isSystem = true).asEntity())
            }
        }
    }

    /**
     * 保存卡面模板。
     *
     * 内置卡面只更新可编辑属性。自定义图片在保存前拷贝并压缩至应用私有目录。
     *
     * @param template 待保存的卡面模板
     * @return 模板 ID
     */
    override suspend fun saveTemplate(template: CardTemplate): Long = withContext(ioDispatcher) {
        require(template.name.isNotBlank() && template.coverUri.isNotBlank()) { "请填写卡面名称并选择图片" }
        val templateDao = database.cardTemplateDao()
        if (BuiltInCardFace.byId(template.id) != null) {
            templateDao.updateBuiltInTemplateProperties(template.id, template.name, template.textColor)
            return@withContext template.id
        }
        val normalized = template.copy(id = template.id.coerceAtLeast(0))
        val stable = normalized.copy(coverUri = storeImage(normalized.coverUri))
        if (stable.id == 0L) templateDao.insertTemplate(stable.asEntity())
        else { templateDao.updateTemplate(stable.asEntity()); stable.id }
    }

    /**
     * 将指定 URI 的图片转存至应用私有目录并返回文件路径 URI。
     *
     * @param uri 图片源 URI
     * @return 私有存储中的文件 URI 字符串
     */
    override suspend fun copyImage(uri: Uri): String = withContext(ioDispatcher) { storeImage(uri.toString()) }

    private fun storeImage(value: String): String {
        val uri = Uri.parse(value)
        if (uri.scheme != "content") return value
        val data = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytesLimited(8 * 1024 * 1024) }
        return writeImage(data)
    }

    private fun writeImage(bytes: ByteArray): String {
        require(bytes.size <= 8 * 1024 * 1024) { "图片不能超过 8 MB" }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth in 1..16000 && bounds.outHeight in 1..16000) { "图片格式或尺寸无效" }
        val options = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 2048) inSampleSize *= 2
        }
        val bitmap = requireNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "无法读取图片" }
        val file = File(context.filesDir, "card-${UUID.randomUUID()}.img")
        try {
            file.outputStream().use { output ->
                val format = if (bitmap.hasAlpha()) android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.JPEG
                check(bitmap.compress(format, 92, output)) { "无法保存图片" }
            }
        } catch (error: Exception) {
            if (file.exists() && !file.delete()) timber.log.Timber.w("Unable to remove incomplete card image")
            throw error
        } finally { bitmap.recycle() }
        return Uri.fromFile(file).toString()
    }

    /**
     * 将指定时间范围内的交易导出为 CSV 或 Excel 文件并写入目标 URI。
     *
     * @param uri 目标写入 URI
     * @param excel 为 true 导出为 Excel 格式，否则导出为 CSV 格式
     * @param start 导出区间开始时间戳（毫秒）
     * @param end 导出区间结束时间戳（毫秒）
     * @return 导出的交易笔数
     */
    override suspend fun exportBills(uri: Uri, excel: Boolean, start: Long, end: Long): Int = withContext(ioDispatcher) {
        val details = database.transactionDao().getPopulatedTransactionsBetween(start, end).first().map { it.asExternalModel() }
        val header = listOf("交易时间", "金额", "收支类型", "分类", "备注", "账户", "转入账户", "币种", "来源交易号", "转入金额", "主要货币", "主要货币金额", "主要货币汇率", "汇率日期")
        val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())
        val rows = listOf(header) + details.map { detail ->
            val transaction = detail.transaction
            listOf(dateFormat.format(Instant.ofEpochMilli(transaction.transactionTime)),
                BigDecimal.valueOf(transaction.amount, 2).toPlainString(),
                when (transaction.type) { TransactionType.EXPENSE -> "支出"; TransactionType.INCOME -> "收入"; TransactionType.TRANSFER -> "转账" },
                detail.category.category.name, transaction.note.orEmpty(), detail.account?.name.orEmpty(), detail.toAccount?.name.orEmpty(), detail.originalCurrency, transaction.importKey.orEmpty(),
                transaction.toAmount?.let { BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty(), transaction.baseCurrency.orEmpty(),
                transaction.baseAmount?.let { BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty(), transaction.baseRate.orEmpty(), transaction.baseRateDate.orEmpty())
        }
        val bytes = if (excel) BillFileCodec.workbook(rows) else BillFileCodec.csv(rows)
        write(uri, bytes)
        details.size
    }

    /** 使用同一汇总币种解析无账户账单和计算入库估值。 */
    private suspend fun readImport(
        uri: Uri,
        rule: BillParseRule,
        selectedAccountId: Long?,
        primaryCurrency: String,
    ): List<Transaction> {
        require(rule.valid) { "解析规则无效" }
        val rows = BillFileCodec.read(read(uri, BillFileCodec.MAX_BYTES))
        val accounts = database.accountDao().getAllAccountsOnce().map { it.asExternalModel() }.filterNot { it.isDeleted }
        val categories = database.categoryDao().getAllCategoriesOnce().map { it.asExternalModel() }.filterNot { it.isDeleted }
        return cn.turingzy.ledger.data.transfer.BillImportPlanner.plan(rows, rule, selectedAccountId, accounts, categories, primaryCurrency)
    }

    /**
     * 预解析账单并生成导入规划，返回有效条数、确定重复条数与疑似重复条数，不写入数据库。
     *
     * @param uri 账单文件 URI
     * @param rule 账单解析规则
     * @param selectedAccountId 目标账户 ID，空值表示无账户
     */
    override suspend fun previewImport(uri: Uri, rule: BillParseRule, selectedAccountId: Long?): BillImportResult = withContext(ioDispatcher) {
        val primary = preferences.preferences.first().primaryCurrency
        val transactions = readImport(uri, rule, selectedAccountId, primary)
        val plan = planBillImport(transactions, database.transactionDao().getAllTransactionsOnce().map { it.asExternalModel() }, false)
        BillImportResult(plan.transactions.size, plan.duplicates, plan.possibleDuplicates)
    }

    /**
     * 解析账单并将其正式导入数据库。
     *
     * 在事务中执行去重、多币种交易估值、原子更新账户余额及插入交易记录。
     *
     * @param uri 账单文件 URI
     * @param rule 账单解析规则
     * @param selectedAccountId 目标账户 ID，空值表示无账户
     * @param includePossibleDuplicates 是否导入疑似重复项
     */
    override suspend fun importBills(uri: Uri, rule: BillParseRule, selectedAccountId: Long?, includePossibleDuplicates: Boolean): BillImportResult = withContext(ioDispatcher) {
        val primary = preferences.preferences.first().primaryCurrency
        val transactions = readImport(uri, rule, selectedAccountId, primary)
        val prepared = planBillImport(transactions, database.transactionDao().getAllTransactionsOnce().map { it.asExternalModel() }, includePossibleDuplicates)
        val accounts = database.accountDao().getAllAccountsOnce().associate { it.accountId to it.asExternalModel() }
        val pending = prepared.transactions.map { transaction ->
            val currency = transaction.accountId?.let { accounts.getValue(it).currency } ?: requireNotNull(transaction.unassignedCurrency)
            valuation.transaction(transaction, currency, transaction.toAccountId?.let(accounts::getValue), primary)
        }
        database.withTransaction {
            val plan = planBillImport(pending, database.transactionDao().getAllTransactionsOnce().map { it.asExternalModel() }, includePossibleDuplicates)
            val balances = database.accountDao().getAllAccountsOnce().associate { it.accountId to it.currentBalance }.toMutableMap()
            plan.transactions.forEach { transaction ->
                currentCoroutineContext().ensureActive()
                fun add(id: Long, delta: Long) { balances[id] = Math.addExact(balances.getValue(id), delta) }
                check(database.categoryDao().getCategoryByIdOnce(transaction.categoryId) != null) { "导入分类已删除" }
                transaction.accountId?.let { id ->
                    check(database.accountDao().getAccountByIdOnce(id) != null) { "导入账户已删除" }
                    add(id, if (transaction.type == TransactionType.INCOME) transaction.amount else -transaction.amount)
                }
                transaction.toAccountId?.let { id ->
                    check(database.accountDao().getAccountByIdOnce(id) != null) { "转入账户已删除" }
                    add(id, checkNotNull(transaction.toAmount))
                }
                database.transactionDao().insertTransaction(transaction.asEntity())
            }
            balances.forEach { (id, balance) ->
                val account = database.accountDao().getAccountByIdOnce(id)
                if (account != null && account.currentBalance != balance) database.accountDao().updateAccount(account.copy(currentBalance = balance, baseBalance = null))
            }
            BillImportResult(plan.transactions.size, prepared.duplicates + plan.duplicates, if (includePossibleDuplicates) 0 else prepared.possibleDuplicates + plan.possibleDuplicates)
        }
    }

    private fun read(uri: Uri, limit: Int) = requireNotNull(context.contentResolver.openInputStream(uri)) { "无法读取文件" }
        .use { it.readBytesLimited(limit) }

    private suspend fun write(uri: Uri, bytes: ByteArray) {
        currentCoroutineContext().ensureActive()
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "无法写入文件" }.use { it.write(bytes) }
    }

}
