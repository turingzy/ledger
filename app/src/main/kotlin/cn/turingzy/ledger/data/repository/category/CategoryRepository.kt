package cn.turingzy.ledger.data.repository.category

import cn.turingzy.ledger.model.category.CategoryWithIcon
import kotlinx.coroutines.flow.Flow

/**
 * 分类数据仓库接口。
 *
 * 提供有效交易分类及其关联图标的查询。
 */
interface CategoryRepository {
    /**
     * 获取分类列表及其图标的响应式流。
     *
     * @return 分类及其图标列表的流
     */
    fun getCategoriesStream(): Flow<List<CategoryWithIcon>>
}
