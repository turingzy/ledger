package cn.turingzy.ledger.data.repository.account

import cn.turingzy.ledger.data.database.dao.CardTemplateDao
import cn.turingzy.ledger.model.account.BuiltInCardFace
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultCardTemplateRepositoryTest {
    @Test
    fun onlyCustomCardFacesCanBeDeleted() = runTest {
        val dao = mockk<CardTemplateDao>()
        val repository = DefaultCardTemplateRepository(dao, StandardTestDispatcher(testScheduler))
        coEvery { dao.softDeleteTemplate(42L) } returns 1

        for (face in BuiltInCardFace.entries) {
            val failure = runCatching { repository.deleteTemplate(face.id) }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
        }
        repository.deleteTemplate(42L)

        coVerify(exactly = 1) { dao.softDeleteTemplate(any()) }
        coVerify(exactly = 1) { dao.softDeleteTemplate(42L) }
    }
}
