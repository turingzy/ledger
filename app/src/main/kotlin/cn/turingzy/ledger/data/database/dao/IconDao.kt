package cn.turingzy.ledger.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.turingzy.ledger.data.database.entity.IconEntity

/**
 * 系统图标数据访问对象 (DAO)。
 *
 * 管理分类和账户等实体引用的矢量图标或图片资源名称。
 */
@Dao
interface IconDao {
    /**
     * 插入单个图标，主键冲突时替换。
     *
     * @param icon 图标实体
     * @return 新图标的主键 ID
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIcon(icon: IconEntity): Long

    /**
     * 批量插入图标（初始化种子数据，冲突时忽略）。
     *
     * @param icons 图标实体列表
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIcons(icons: List<IconEntity>)
}
