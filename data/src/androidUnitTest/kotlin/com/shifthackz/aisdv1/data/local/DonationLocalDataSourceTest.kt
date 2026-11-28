package com.shifthackz.aisdv1.data.local

import com.shifthackz.aisdv1.data.donate.DonationFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Test
import com.shifthackz.aisdv1.storage.db.persistent.dao.DonationDao

/**
 * Protects persistent mapping, first-launch absence and storage failure propagation.
 *
 * @author Dmitriy Moroz
 */
class DonationLocalDataSourceTest {
    private val dao = mockk<DonationDao>()
    private val source = DonationLocalDataSource(dao)

    @Test
    fun `given donation local source with a complete snapshot, cache is read, expected exact domain fields and order`() =
        runTest {
            // Given
            coEvery { dao.read() } returns DonationFixtures.snapshot

            // When
            val result = source.read().getOrThrow()

            // Then
            assertEquals(DonationFixtures.catalog, result)
        }

    @Test
    fun `given donation local source before the first save, cache is read, expected null rather than a fabricated catalog`() =
        runTest {
            // Given
            coEvery { dao.read() } returns null

            // When
            val result = source.read().getOrThrow()

            // Then
            assertNull(result)
        }

    @Test
    fun `given donation local source with published content, cache is written, expected one atomic complete snapshot`() =
        runTest {
            // Given
            coEvery { dao.replace(any()) } returns Unit

            // When
            source.save(DonationFixtures.catalog).getOrThrow()

            // Then
            coVerify(exactly = 1) { dao.replace(DonationFixtures.snapshot) }
        }

    @Test
    fun `given donation local source with storage failures, read and write fail, expected original Result failures`() =
        runTest {
            // Given
            val failure = IllegalStateException("Room failed")
            coEvery { dao.read() } throws failure
            coEvery { dao.replace(any()) } throws failure

            // When
            val read = source.read()
            val write = source.save(DonationFixtures.catalog)

            // Then
            assertSame(failure, read.exceptionOrNull())
            assertSame(failure, write.exceptionOrNull())
        }

    @Test
    fun `given donation local source with CancellationException, read and write abort, expected both errors propagate`() =
        runTest {
            // Given
            val failure = CancellationException("Storage aborted")
            coEvery { dao.read() } throws failure
            coEvery { dao.replace(any()) } throws failure

            // When
            val read = runCatching { source.read() }.exceptionOrNull()
            val write = runCatching { source.save(DonationFixtures.catalog) }.exceptionOrNull()

            // Then
            assertSame(failure, read)
            assertSame(failure, write)
        }

    @Test
    fun `given donation local source with AssertionError, read and write abort, expected both errors propagate`() =
        runTest {
            // Given
            val failure = AssertionError("Storage aborted")
            coEvery { dao.read() } throws failure
            coEvery { dao.replace(any()) } throws failure

            // When
            val read = runCatching { source.read() }.exceptionOrNull()
            val write = runCatching { source.save(DonationFixtures.catalog) }.exceptionOrNull()

            // Then
            assertSame(failure, read)
            assertSame(failure, write)
        }
}
