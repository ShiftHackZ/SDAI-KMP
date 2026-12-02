package com.shifthackz.aisdv1.data.repository

import com.shifthackz.aisdv1.data.donate.DonationFixtures
import com.shifthackz.aisdv1.data.local.DonationLocalDataSource
import com.shifthackz.aisdv1.data.remote.DonationRemoteDataSource
import com.shifthackz.aisdv1.network.api.sdai.SdaiAppApi
import com.shifthackz.aisdv1.storage.db.persistent.dao.DonationDao
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogSnapshot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Test
import io.mockk.coVerifySequence
import com.shifthackz.aisdv1.domain.datasource.DonationDataSource

/**
 * Confirms that every repository operation delegates and leaves recovery in the use case.
 *
 * @author Dmitriy Moroz
 */
class DonationRepositoryImplTest {
    private val remote = mockk<DonationDataSource.Remote>()
    private val local = mockk<DonationDataSource.Local>()
    private val repository = DonationRepositoryImpl(remote, local)

    @Test
    fun `given donation repository with independent sources, fetch read and write run, expected delegation without policy`() =
        runTest {
            // Given
            coEvery { remote.fetch() } returns Result.success(DonationFixtures.catalog)
            coEvery { local.read() } returns Result.success(null)
            coEvery { local.save(DonationFixtures.catalog) } returns Result.success(Unit)

            // When
            val fetched = repository.fetch().getOrThrow()
            val cached = repository.readCache().getOrThrow()
            repository.writeCache(fetched).getOrThrow()

            // Then
            assertSame(DonationFixtures.catalog, fetched)
            assertNull(cached)
            coVerifySequence { remote.fetch(); local.read(); local.save(DonationFixtures.catalog) }
        }

    @Test
    fun `given donation repository with remote failure, catalog is fetched, expected failure without fallback or cache mutation`() =
        runTest {
            // Given
            val failure = IllegalStateException("Offline")
            coEvery { remote.fetch() } returns Result.failure(failure)

            // When
            val result = repository.fetch()

            // Then
            assertSame(failure, result.exceptionOrNull())
            coVerify(exactly = 0) { local.read(); local.save(any()) }
        }

    @Test
    fun `given donation repository with local failures, cache is read and written, expected errors preserved without network access`() =
        runTest {
            // Given
            val failure = IllegalStateException("Disk full")
            coEvery { local.read() } returns Result.failure(failure)
            coEvery { local.save(any()) } returns Result.failure(failure)

            // When
            val read = repository.readCache()
            val write = repository.writeCache(DonationFixtures.catalog)

            // Then
            assertSame(failure, read.exceptionOrNull())
            assertSame(failure, write.exceptionOrNull())
            coVerify(exactly = 0) { remote.fetch() }
        }

    @Test
    fun `given donation repository with published and saved revisions, an empty revision replaces payment choices, expected cache retains exact data then clears old destinations`() =
        runTest {
            // Given
            val api = mockk<SdaiAppApi>()
            val dao = mockk<DonationDao>()
            var saved: DonationCatalogSnapshot? = null
            coEvery { dao.replace(any()) } coAnswers { saved = firstArg() }
            coEvery { dao.read() } coAnswers { saved }
            val empty = DonationFixtures.raw.copy(schemaVersion = 18, groups = emptyList())
            coEvery { api.fetchDonationOptions() } returnsMany listOf(DonationFixtures.raw, empty)
            val donations =
                DonationRepositoryImpl(DonationRemoteDataSource(api), DonationLocalDataSource(dao))

            // When
            donations.writeCache(donations.fetch().getOrThrow()).getOrThrow()
            val original = donations.readCache().getOrThrow()
            val replacement = donations.fetch().getOrThrow()
            donations.writeCache(replacement).getOrThrow()
            val updated = donations.readCache().getOrThrow()

            // Then
            assertEquals(DonationFixtures.catalog, original)
            assertEquals(
                DonationFixtures.catalog.copy(schemaVersion = 18, groups = emptyList()),
                updated
            )
            coVerify(exactly = 2) { dao.replace(any()) }
        }
}
