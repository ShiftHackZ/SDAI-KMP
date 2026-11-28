package com.shifthackz.aisdv1.data.remote

import com.shifthackz.aisdv1.data.donate.DonationFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import com.shifthackz.aisdv1.network.api.sdai.SdaiAppApi

/**
 * Checks the transport boundary without imposing runtime catalog validation or fallback.
 *
 * @author Dmitriy Moroz
 */
class DonationRemoteDataSourceTest {
    private val api = mockk<SdaiAppApi>()
    private val source = DonationRemoteDataSource(api)

    @Test
    fun `given donation remote source with a future format version, catalog is fetched, expected typed response mapped without rejection`() =
        runTest {
            // Given
            coEvery { api.fetchDonationOptions() } returns DonationFixtures.raw

            // When
            val result = source.fetch().getOrThrow()

            // Then
            assertEquals(DonationFixtures.catalog, result)
            coVerify(exactly = 1) { api.fetchDonationOptions() }
        }

    @Test
    fun `given donation remote source with an empty publication, catalog is fetched, expected successful empty revision`() =
        runTest {
            // Given
            coEvery { api.fetchDonationOptions() } returns DonationFixtures.raw.copy(groups = emptyList())

            // When
            val result = source.fetch().getOrThrow()

            // Then
            assertEquals(DonationFixtures.catalog.copy(groups = emptyList()), result)
        }

    @Test
    fun `given donation remote source with IllegalStateException, API operation fails, expected original Result failure`() =
        runTest {
            // Given
            val failure = IllegalStateException("Download failed")
            coEvery { api.fetchDonationOptions() } throws failure

            // When
            val result = source.fetch()

            // Then
            assertSame(failure, result.exceptionOrNull())
        }

    @Test
    fun `given donation remote source with CancellationException, API operation fails, expected error propagates`() =
        runTest {
            // Given
            val failure = CancellationException("Download failed")
            coEvery { api.fetchDonationOptions() } throws failure

            // When
            val error = runCatching { source.fetch() }.exceptionOrNull()

            // Then
            assertSame(failure, error)
        }

    @Test
    fun `given donation remote source with AssertionError, API operation fails, expected error propagates`() =
        runTest {
            // Given
            val failure = AssertionError("Download failed")
            coEvery { api.fetchDonationOptions() } throws failure

            // When
            val error = runCatching { source.fetch() }.exceptionOrNull()

            // Then
            assertSame(failure, error)
        }
}
