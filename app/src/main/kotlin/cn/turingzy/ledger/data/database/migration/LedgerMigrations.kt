package cn.turingzy.ledger.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import cn.turingzy.ledger.data.database.seed.seedExpandedSystemCategories
import cn.turingzy.ledger.model.transfer.BillParseRule
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * 数据库版本 1 -> 2 迁移：
 *
 * 修正内置转账分类（ID 为 11）的分类类型，从 EXPENSE 更新为 TRANSFER。
 */
internal val Migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            UPDATE tb_category SET type = 'TRANSFER'
            WHERE category_id = 11 AND is_system = 1 AND type = 'EXPENSE' AND is_deleted = 0
            """.trimIndent(),
        )
    }
}

/**
 * 数据库版本 2 -> 3 迁移：
 *
 * 在 `tb_transaction` 表中新增 `import_key` 字段，用于账单导入时的幂等去重校验。
 */
internal val Migration2To3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tb_transaction ADD COLUMN import_key TEXT")
    }
}

/**
 * 数据库版本 3 -> 4 迁移：
 *
 * 1. 在 `tb_transaction` 中增加基准货币折算金额、转账汇率及快照列。
 * 2. 在 `tb_account` 中增加基准货币估值缓存列。
 * 3. 历史转账记录默认设置 `to_amount = amount`。
 * 4. 新建汇率表 `tb_exchange_rate`。
 */
internal val Migration3To4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("base_amount INTEGER", "base_currency TEXT", "base_rate TEXT", "base_rate_date TEXT", "to_amount INTEGER", "transfer_rate TEXT", "currency_snapshots TEXT NOT NULL DEFAULT '[]'").forEach {
            db.execSQL("ALTER TABLE tb_transaction ADD COLUMN $it")
        }
        listOf("base_balance INTEGER", "base_currency TEXT", "base_rate TEXT", "base_rate_date TEXT").forEach {
            db.execSQL("ALTER TABLE tb_account ADD COLUMN $it")
        }
        db.execSQL("UPDATE tb_transaction SET to_amount = amount WHERE type = 'TRANSFER'")
        db.execSQL("CREATE TABLE IF NOT EXISTS tb_exchange_rate (date TEXT NOT NULL, currency TEXT NOT NULL, perUsd TEXT NOT NULL, manual INTEGER NOT NULL, PRIMARY KEY(date, currency))")
    }
}

/**
 * 数据库版本 4 -> 5 迁移：
 *
 * 在 `tb_exchange_rate` 汇率表中增加 `updated_at_millis` 字段，用于记录汇率拉取或修改时间戳。
 */
internal val Migration4To5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tb_exchange_rate ADD COLUMN updated_at_millis INTEGER")
    }
}

/** 为已有账本补充常用收支分类，保持交易与分类原有的引用关系。 */
internal val Migration5To6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) = db.seedExpandedSystemCategories()
}

/** 为钱包增加本机加密的银行卡信息，保留原有卡号字段供历史账户读取。 */
internal val Migration6To7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tb_account ADD COLUMN encrypted_card_details TEXT")
    }
}

/** 重建交易表以支持可空来源账户，同时保留历史金额、汇率快照和外键。 */
internal val Migration7To8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE transaction_new (
                transaction_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type TEXT NOT NULL,
                amount INTEGER NOT NULL, account_id INTEGER, to_account_id INTEGER, category_id INTEGER NOT NULL,
                transaction_time INTEGER NOT NULL, note TEXT, is_deleted INTEGER NOT NULL DEFAULT 0,
                import_key TEXT, base_amount INTEGER, base_currency TEXT, base_rate TEXT, base_rate_date TEXT,
                to_amount INTEGER, transfer_rate TEXT, currency_snapshots TEXT NOT NULL DEFAULT '[]', unassigned_currency TEXT,
                FOREIGN KEY(account_id) REFERENCES tb_account(account_id) ON UPDATE CASCADE ON DELETE RESTRICT,
                FOREIGN KEY(to_account_id) REFERENCES tb_account(account_id) ON UPDATE CASCADE ON DELETE RESTRICT,
                FOREIGN KEY(category_id) REFERENCES tb_category(category_id) ON UPDATE CASCADE ON DELETE RESTRICT
            )
        """.trimIndent())
        val columns = "transaction_id, type, amount, account_id, to_account_id, category_id, transaction_time, note, " +
            "is_deleted, import_key, base_amount, base_currency, base_rate, base_rate_date, to_amount, transfer_rate, currency_snapshots"
        db.execSQL("INSERT INTO transaction_new ($columns) SELECT $columns FROM tb_transaction")
        db.execSQL("DROP TABLE tb_transaction")
        db.execSQL("ALTER TABLE transaction_new RENAME TO tb_transaction")
        db.execSQL("CREATE INDEX idx_transaction_time_deleted ON tb_transaction(is_deleted ASC, transaction_time DESC)")
        db.execSQL("CREATE INDEX idx_transaction_account ON tb_transaction(account_id, is_deleted)")
        db.execSQL("CREATE INDEX idx_transaction_to_account ON tb_transaction(to_account_id, is_deleted)")
        db.execSQL("CREATE INDEX idx_transaction_category_time ON tb_transaction(category_id, is_deleted, transaction_time)")
    }
}


/** 重建导入规则表，移除旧归属列，只留下符合当前格式的规则。 */
internal val Migration8To9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE parse_rule_new (
                rule_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                start_row INTEGER NOT NULL DEFAULT 2,
                mapping_config TEXT NOT NULL,
                is_system INTEGER NOT NULL DEFAULT 0,
                is_deleted INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        val columns = "rule_id, name, start_row, mapping_config, is_system, is_deleted"
        db.query("SELECT $columns FROM tb_parse_rule").use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                val startRow = cursor.getInt(2)
                val config = cursor.getString(3)
                val rule = try {
                    Json.decodeFromString<BillParseRule>(config)
                } catch (_: SerializationException) {
                    continue
                }
                if (!rule.copy(name = name, startRow = startRow.toString()).valid) continue
                db.execSQL(
                    "INSERT INTO parse_rule_new ($columns) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf(cursor.getLong(0), name, startRow, config, cursor.getInt(4), cursor.getInt(5)),
                )
            }
        }
        db.execSQL("DROP TABLE tb_parse_rule")
        db.execSQL("ALTER TABLE parse_rule_new RENAME TO tb_parse_rule")
    }
}
