package com.shifthackz.aisdv1.data.repository

import com.shifthackz.aisdv1.data.donate.DonationFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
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
}
