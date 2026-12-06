package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.data.database.dao.CardTemplateDao
import cn.turingzy.ledger.data.database.mapper.asExternalModel
import cn.turingzy.ledger.data.database.seed.ensureBuiltInCardFaces
import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.di.Dispatcher
import cn.turingzy.ledger.di.LedgerDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * [CardTemplateRepository] 的默认实现。
 *
 * 初次加载模板时确保内置卡面存在，并提供自定义卡面的软删除操作。
 *
 * @property cardTemplateDao 卡片模板数据访问对象
 * @property ioDispatcher 用于执行数据库操作的 IO 协程调度器
 */
class DefaultCardTemplateRepository @Inject constructor(
    private val cardTemplateDao: CardTemplateDao,
    @param:Dispatcher(LedgerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : CardTemplateRepository {

    /**
     * 获取所有卡片模板流。
     *
     * 在流开始时自动确保内置卡面存在，并在 IO 调度器上转换为领域模型。
     */
    override fun getTemplatesStream(): Flow<List<CardTemplate>> =
        cardTemplateDao.getAllTemplates()
            .onStart { cardTemplateDao.ensureBuiltInCardFaces() }
            .map { list -> list.map { it.asExternalModel() } }
            .flowOn(ioDispatcher)

    /**
     * 软删除指定 ID 的自定义卡片模板，内置卡面始终保留。
     *
     * @param id 待删除的模板 ID
     */
    override suspend fun deleteTemplate(id: Long) {
        withContext(ioDispatcher) {
            require(BuiltInCardFace.byId(id) == null)
            cardTemplateDao.softDeleteTemplate(id)
        }
    }
}
