package cn.turingzy.ledger.data.database.seed

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import cn.turingzy.ledger.data.database.LedgerDatabase
import cn.turingzy.ledger.model.category.CategoryType
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies that a new ledger contains the full set of system categories. */
class ExpandedSystemCategoriesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun freshLedgerHasDistinctIconsAcrossAllBuiltInCategories() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).build()
        try {
            coroutineScope { DefaultDatabaseSeeder.seedInitialData(database, this) }

            val categories = database.categoryDao().getAllCategoriesOnce()
            assertEquals(23, categories.count { it.type == CategoryType.EXPENSE })
            assertEquals(19, categories.count { it.type == CategoryType.INCOME })
            assertEquals(1, categories.count { it.type == CategoryType.TRANSFER })
            assertEquals(categories.size, categories.map { it.iconId }.distinct().size)
        } finally {
            database.close()
        }
    }
}
