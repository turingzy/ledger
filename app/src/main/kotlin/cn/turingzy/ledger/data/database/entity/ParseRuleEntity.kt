package cn.turingzy.ledger.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 账单导入解析规则数据库实体，对应表 `tb_parse_rule`。
 *
 * 存储 CSV/Excel 账单文件的列映射配置及兜底分类。
 *
 * @property ruleId 规则唯一标识，自增主键
 * @property name 规则显示名称（如“微信账单导出”、“支付宝账单导出”）
 * @property startRow 账单数据起始行号（从 1 开始，跳过表头）
 * @property mappingConfig 列映射规则的 JSON 序列化配置字符串
 * @property isSystem 是否为系统预置规则
 * @property isDeleted 软删除标记，true 表示已被软删除
 */
@Entity(tableName = "tb_parse_rule")
data class ParseRuleEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "rule_id")
    val ruleId: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "start_row", defaultValue = "2")
    val startRow: Int = 2,
    @ColumnInfo(name = "mapping_config")
    val mappingConfig: String,
    @ColumnInfo(name = "is_system", defaultValue = "0")
    val isSystem: Boolean = false,
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Boolean = false,
)

