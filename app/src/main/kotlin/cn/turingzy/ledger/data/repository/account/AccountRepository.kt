package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.model.account.AccountWithTemplate
import kotlinx.coroutines.flow.Flow

/**
 * 账户数据仓库接口。
 *
 * 提供账户数据的查询、创建、资料更新和软删除。
 */
interface AccountRepository {
    /**
     * 获取所有账户及其关联卡片模板列表的响应式流。
     *
     * 账户金额会自动折算为主币种基准金额。
     */
    fun getAccountsStream(): Flow<List<AccountWithTemplate>>

    /** 钱包账户和本机卡号同时就绪，切卡时可以直接使用新账户的卡号。 */
    fun getWalletAccountsStream(): Flow<List<AccountWithTemplate>>

    /**
     * 获取指定账户及其关联卡面，并读取本机保存的银行卡信息。
     *
     * @param id 账户 ID
     * @return 包含账户详情的流；若不存在则发射 null
     */
    fun getAccountDetails(id: Long): Flow<AccountWithTemplate?>

    /**
     * 创建新账户。
     *
     * @param account 待创建的账户信息
     * @return 新创建账户的自增 ID
     */
    suspend fun createAccount(account: Account): Long

    /** 仅保存详情页的可编辑字段，未修改卡号时保留已存卡号和加密信息。 */
    suspend fun updateAccountDetails(account: Account, cardNumberChanged: Boolean)

    /** 独立修改资产统计开关，不覆盖详情编辑的字段。 */
    suspend fun setAccountIncludedInTotal(id: Long, included: Boolean)

    /**
     * 软删除指定 ID 的账户。
     *
     * @param id 待删除的账户 ID
     */
    suspend fun deleteAccount(id: Long)
}
