package cn.turingzy.ledger.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import cn.turingzy.ledger.data.database.entity.CategoryEntity
import cn.turingzy.ledger.data.database.entity.PopulatedCategory
import kotlinx.coroutines.flow.Flow

/**
 * 交易分类数据访问对象 (DAO)。
 *
 * 提供分类与关联图标查询及初始数据写入。
 */
@Dao
interface CategoryDao {
    /**
     * 查询所有分类记录，供账单导入和种子数据校验使用。
     */
    @Query("SELECT * FROM tb_category")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    /**
     * 插入单个分类，若主键冲突则替换。
     *
     * @param category 分类实体
     * @return 新分类的主键 ID
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    /**
     * 批量插入分类（用于初始化种子数据，冲突时忽略）。
     *
     * @param categories 分类实体列表
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    /**
     * 获取所有未删除分类及其图标信息的响应式数据流。
     *
     * 按排序权重 [CategoryEntity.sortOrder] 升序及 ID 升序排列。
     */
    @Transaction
    @Query("SELECT * FROM tb_category WHERE is_deleted = 0 ORDER BY sort_order ASC, category_id ASC")
    fun getPopulatedCategories(): Flow<List<PopulatedCategory>>

    /**
     * 一次性查询未删除的指定分类实体。
     *
     * @param id 分类 ID
     * @return 分类实体，若不存在或已删除则返回 null
     */
    @Query("SELECT * FROM tb_category WHERE category_id = :id AND is_deleted = 0")
    suspend fun getCategoryByIdOnce(id: Long): CategoryEntity?
}
