package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.data.repository.currency.ExchangeRateRepository
import cn.turingzy.ledger.data.repository.currency.MoneyValuation
import cn.turingzy.ledger.data.repository.settings.AppPreferencesRepository
import cn.turingzy.ledger.data.database.dao.AccountDao
import cn.turingzy.ledger.data.database.mapper.asEntity
import cn.turingzy.ledger.data.database.mapper.asExternalModel
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.resolveBuiltInAppearance
import cn.turingzy.ledger.model.account.AccountWithTemplate
import cn.turingzy.ledger.di.Dispatcher
import cn.turingzy.ledger.di.LedgerDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import timber.log.Timber

/**
 * [AccountRepository] 的默认实现。
 *
 * 结合 [AccountDao]、用户偏好设置以及汇率信息，在指定的 IO 调度器上处理账户的持久化和多币种估值。
 *
 * @property accountDao 账户数据访问对象
 * @property preferences 用户偏好设置仓库，提供当前主币种配置
 * @property valuation 货币估值计算工具，用于换算账户基准余额
 * @property rates 汇率仓库，监听汇率变动
 * @property ioDispatcher 用于执行数据库及后台计算的 IO 协程调度器
 */
class DefaultAccountRepository @Inject constructor(
    private val accountDao: AccountDao,
    private val preferences: AppPreferencesRepository,
    private val valuation: MoneyValuation,
    private val rates: ExchangeRateRepository,
    @param:Dispatcher(LedgerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val cardCipher: BankCardDetailsCipher,
    private val templates: CardTemplateRepository,
) : AccountRepository {

    /**
     * 获取所有账户及其关联卡片模板的流，并结合当前主币种和汇率计算基准金额。
     */
    override fun getAccountsStream(): Flow<List<AccountWithTemplate>> = observeAccounts()

    /** 钱包读取账户时同时解密卡号，且只向列表提供展示所需的号码。 */
    override fun getWalletAccountsStream(): Flow<List<AccountWithTemplate>> = observeAccounts(includeCardDetails = true)

    /** 详情查询先按账户筛选，普通列表查询无需解密银行卡资料。 */
    private fun observeAccounts(
        accountId: Long? = null,
        includeCardDetails: Boolean = accountId != null,
    ): Flow<List<AccountWithTemplate>> =
        accountDao.getPopulatedAccounts()
            .map { entries ->
                val selected = if (accountId == null) entries else entries.filter { it.account.accountId == accountId }
                selected.map { entry ->
                    val model = entry.asExternalModel()
                    if (!includeCardDetails) model else model.copy(account = model.account.copy(
                        cardDetails = entry.account.encryptedCardDetails?.let { encrypted ->
                            try {
                                cardCipher.decrypt(encrypted)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                Timber.w("Unable to read device-local card details")
                                null
                            }
                        },
                    ))
                }
            }
            .combine(preferences.primaryCurrency) { accounts, primary -> accounts to primary }
            .combine(rates.changes) { (accounts, primary), _ -> valuation.accounts(accounts, primary) }
            .combine(templates.getTemplatesStream()) { accounts, faces ->
                accounts.map { it.copy(template = it.template.resolveBuiltInAppearance(faces)) }
            }
            .flowOn(ioDispatcher)

    /**
     * 根据账户 ID 获取指定账户及卡片模板信息。
     *
     * @param id 账户 ID
     */
    override fun getAccountDetails(id: Long): Flow<AccountWithTemplate?> =
        observeAccounts(accountId = id).map { it.firstOrNull() }

    /**
     * 创建账户。如果初始余额不为 0 且当前余额为 0，则默认将当前余额设置为初始余额。
     *
     * @param account 待创建的账户
     * @return 新账户自增 ID
     */
    override suspend fun createAccount(account: Account): Long =
        withContext(ioDispatcher) {
            val accountToSave = if (account.currentBalance == 0L && account.initialBalance != 0L) {
                account.copy(currentBalance = account.initialBalance)
            } else {
                account
            }
            accountDao.insertAccount(accountToSave.asEntity().copy(
                encryptedCardDetails = accountToSave.cardDetails?.let(cardCipher::encrypt),
            ))
        }

    /** 仅保存详情页的可编辑字段，避免用页面快照覆盖余额或资产统计开关。 */
    override suspend fun updateAccountDetails(account: Account, cardNumberChanged: Boolean) {
        withContext(ioDispatcher) {
            val encryptedDetails = account.cardDetails?.takeIf { cardNumberChanged }?.let(cardCipher::encrypt)
            check(accountDao.updateAccountDetails(
                account.id, account.name, account.templateId, cardNumberChanged, account.cardNumber, encryptedDetails,
            ) == 1)
        }
    }

    /** 单独保存计入总资产开关，允许详情草稿继续编辑。 */
    override suspend fun setAccountIncludedInTotal(id: Long, included: Boolean) {
        withContext(ioDispatcher) {
            check(accountDao.setAccountIncludedInTotal(id, included) == 1)
        }
    }

    /**
     * 软删除指定 ID 的账户。
     *
     * @param id 待删除的账户 ID
     */
    override suspend fun deleteAccount(id: Long) {
        withContext(ioDispatcher) {
            accountDao.softDeleteAccount(id)
        }
    }
}
