package com.shifthackz.aisdv1.storage.db.persistent

import androidx.room.Room
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationAssetEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogSnapshot
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationGroupEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationOptionEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Checks generated Room snapshot transactions, foreign keys, ordering and persistence.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], manifest = Config.NONE)
class DonationDaoTest {
    private lateinit var database: PersistentDatabase
    private val context get() = RuntimeEnvironment.getApplication()
    private val dao get() = database.donationDao()
    private val snapshot = DonationCatalogSnapshot(
        DonationCatalogEntity(1, 7),
        listOf(DonationGroupEntity("group", 1, 0, "Network", "Base", true)),
        listOf(DonationOptionEntity("wallet", "group", 0, "crypto", "ETH", "0xExact", null)),
        listOf(DonationAssetEntity("wallet", "ETH", 0, "eth")),
    )

    @Before
    fun openDatabase() {
        database =
            Room.inMemoryDatabaseBuilder<PersistentDatabase>(context).allowMainThreadQueries()
                .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun `given donation DAO before first save, cache is read, expected absent snapshot`() =
        runTest {
            // Given
            val source = dao
            // When
            val result = source.read()
            // Then
            assertNull(result)
        }

    @Test
    fun `given donation DAO with shuffled children, publication is saved, expected positions determine group option and currency order`() =
        runTest {
            // Given
            val group = snapshot.groups.single()
            val option = snapshot.options.single()
            val asset = snapshot.assets.single()
            val shuffled = snapshot.copy(
                groups = listOf(group.copy(id = "last", position = 1), group),
                options = listOf(option.copy(id = "other", position = 1), option),
                assets = listOf(asset.copy(symbol = "USDC", position = 1), asset),
            )
            // When
            dao.replace(shuffled)
            val result = requireNotNull(dao.read())
            // Then
            assertEquals(listOf("group", "last"), result.groups.map { it.id })
            assertEquals(listOf("wallet", "other"), result.options.map { it.id })
            assertEquals(listOf("ETH", "USDC"), result.assets.map { it.symbol })
        }

    @Test
    fun `given donation DAO with a saved publication, new destinations replace it, expected removed groups options and assets absent`() =
        runTest {
            // Given
            dao.replace(snapshot)
            val replacement = snapshot.copy(
                catalog = DonationCatalogEntity(1, 8),
                groups = listOf(snapshot.groups.single().copy(id = "new", isEnabled = false)),
                options = emptyList(),
                assets = emptyList(),
            )
            // When
            dao.replace(replacement)
            val result = dao.read()
            // Then
            assertEquals(replacement, result)
        }

    @Test
    fun `given donation DAO with receiving addresses, publisher removes all groups, expected empty saved revision with no old children`() =
        runTest {
            // Given
            dao.replace(snapshot)
            val empty =
                snapshot.copy(groups = emptyList(), options = emptyList(), assets = emptyList())
            // When
            dao.replace(empty)
            val result = dao.read()
            // Then
            assertNotNull(result)
            assertEquals(empty, result)
        }

    @Test
    fun `given donation DAO with a saved publication, duplicate asset insertion fails, expected complete prior snapshot rolls back`() =
        runTest {
            // Given
            dao.replace(snapshot)
            val invalid =
                snapshot.copy(assets = listOf(snapshot.assets.single(), snapshot.assets.single()))
            // When
            val failure = runCatching { dao.replace(invalid) }.exceptionOrNull()
            // Then
            assertNotNull(failure)
            assertEquals(snapshot, dao.read())
        }

    @Test
    fun `given donation DAO with a saved publication, child references an absent parent, expected failure and previous snapshot retained`() =
        runTest {
            // Given
            dao.replace(snapshot)
            val invalid =
                snapshot.copy(options = listOf(snapshot.options.single().copy(groupId = "missing")))
            // When
            val failure = runCatching { dao.replace(invalid) }.exceptionOrNull()
            // Then
            assertNotNull(failure)
            assertEquals(snapshot, dao.read())
        }

    @Test
    fun `given donation DAO in persistent Room storage, database closes and reopens, expected exact catalog survives`() =
        runTest {
            // Given
            val name = "donation-persistent-snapshot"
            context.deleteDatabase(name)
            try {
                withPersistentDatabase(name) { it.donationDao().replace(snapshot) }
                // When
                val result = withPersistentDatabase(name) { it.donationDao().read() }
                // Then
                assertEquals(snapshot, result)
            } finally {
                context.deleteDatabase(name)
            }
        }

    /**
     * Closes each persistent database owner before reopening the same on-disk snapshot.
     *
     * @param name Isolated test database filename.
     * @param action Operation performed while the database is open.
     * @author Dmitriy Moroz
     */
    private suspend fun <T> withPersistentDatabase(
        name: String,
        action: suspend (PersistentDatabase) -> T
    ): T {
        val persistent =
            Room.databaseBuilder<PersistentDatabase>(context, name).allowMainThreadQueries().build()
        return try {
            action(persistent)
        } finally {
            persistent.close()
        }
    }
}
