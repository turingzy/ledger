package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.model.account.CardTemplate
import kotlinx.coroutines.flow.Flow

/**
 * 卡片模板数据仓库接口。
 *
 * 提供卡片外观模板列表与自定义模板的软删除。
 */
interface CardTemplateRepository {
    /**
     * 获取所有可用的卡片模板列表流。
     *
     * 包含内置卡面和自定义卡面模板。
     */
    fun getTemplatesStream(): Flow<List<CardTemplate>>

    /**
     * 软删除指定 ID 的自定义卡片模板。
     *
     * @param id 待删除的模板 ID
     */
    suspend fun deleteTemplate(id: Long)
}
