package cn.turingzy.ledger.data.repository.category

import cn.turingzy.ledger.data.database.dao.CategoryDao
import cn.turingzy.ledger.data.database.mapper.asExternalModel
import cn.turingzy.ledger.model.category.CategoryWithIcon
import cn.turingzy.ledger.di.Dispatcher
import cn.turingzy.ledger.di.LedgerDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * [CategoryRepository] 的默认实现。
 *
 * 通过 [CategoryDao] 在 IO 调度器上读取分类及其关联图标。
 *
 * @property categoryDao 分类数据访问对象
 * @property ioDispatcher 用于执行数据库操作的 IO 协程调度器
 */
class DefaultCategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    @param:Dispatcher(LedgerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : CategoryRepository {

    /**
     * 观察有效分类及其关联图标。
     */
    override fun getCategoriesStream(): Flow<List<CategoryWithIcon>> =
        categoryDao.getPopulatedCategories()
            .map { list -> list.map { it.asExternalModel() } }
            .flowOn(ioDispatcher)
}
