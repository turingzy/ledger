package cn.turingzy.ledger.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import cn.turingzy.ledger.data.database.entity.ParseRuleEntity
import kotlinx.coroutines.flow.Flow

/**
 * 账单短信/通知解析规则数据访问对象 (DAO)。
 *
 * 维护通过正则表达式自动匹配并提取交易信息的规则数据。
 */
@Dao
interface ParseRuleDao {
    /**
     * 检查是否已初始化过默认规则，包含已删除的规则。
     */
    @Query("SELECT EXISTS(SELECT 1 FROM tb_parse_rule)")
    suspend fun hasStoredRules(): Boolean

    /**
     * 插入单个解析规则，主键冲突时替换。
     *
     * @param rule 解析规则实体
     * @return 新规则的主键 ID
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: ParseRuleEntity): Long

    /**
     * 批量插入解析规则（冲突时忽略）。
     *
     * @param rules 解析规则实体列表
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRules(rules: List<ParseRuleEntity>)

    /**
     * 更新解析规则。
     *
     * @param rule 待更新的解析规则实体
     */
    @Update
    suspend fun updateRule(rule: ParseRuleEntity)

    /**
     * 软删除指定解析规则。
     *
     * @param id 规则 ID
     * @return 影响的行数
     */
    @Query("UPDATE tb_parse_rule SET is_deleted = 1 WHERE rule_id = :id")
    suspend fun softDeleteRule(id: Long): Int

    /**
     * 查询所有未删除的解析规则列表流。
     *
     * @return 解析规则列表流，按规则 ID 升序排列
     */
    @Query("SELECT * FROM tb_parse_rule WHERE is_deleted = 0 ORDER BY rule_id ASC")
    fun getAllRules(): Flow<List<ParseRuleEntity>>
}
