package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationContent
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.domain.repository.DonationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifySequence
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Protects online-first policy, persistent fallback, availability filtering and cancellation.
 *
 * @author Dmitriy Moroz
 */
class FetchOrGetDonationOptionsUseCaseImplTest {
    private val repository = mockk<DonationRepository>()
    private val useCase = FetchOrGetDonationOptionsUseCaseImpl(repository)
    private val option =
        DonationOption("wallet", DonationOptionKind.CRYPTO, "BTC", address = "receiving-address")
    private val catalog = DonationCatalog(
        1,
        listOf(DonationGroup("network", "Bitcoin", "Bitcoin", true, listOf(option)))
    )
    private val failure = IllegalStateException("Offline")
    private val cancellation = CancellationException("Route closed")

    @Test
    fun `given donation options with a working publisher, options are loaded, expected fresh catalog saved before returning`() =
        runTest {
            // Given
            coEvery { repository.fetch() } returns Result.success(catalog)
            coEvery { repository.writeCache(catalog) } returns Result.success(Unit)

            // When
            val result = useCase().getOrThrow()

            // Then
            assertEquals(DonationContent(catalog, false), result)
            coVerifySequence { repository.fetch(); repository.writeCache(catalog) }
        }

    @Test
    fun `given donation options with an offline publisher, saved content exists, expected marked cache without writing`() =
        runTest {
            // Given
            coEvery { repository.fetch() } returns Result.failure(failure)
            coEvery { repository.readCache() } returns Result.success(catalog)

            // When
            val result = useCase().getOrThrow()

            // Then
            assertEquals(DonationContent(catalog, true), result)
            coVerifySequence { repository.fetch(); repository.readCache() }
        }

    @Test
    fun `given donation options before the first download, remote fails, expected original failure`() =
        runTest {
            // Given
            coEvery { repository.fetch() } returns Result.failure(failure)
            coEvery { repository.readCache() } returns Result.success(null)

            // When
            val result = useCase()

            // Then
            assertSame(failure, result.exceptionOrNull())
            coVerify(exactly = 0) { repository.writeCache(any()) }
        }

    @Test
    fun `given donation options with unavailable storage, remote and cache reads fail, expected storage failure retained`() =
        runTest {
            // Given
            val storageFailure = IllegalStateException("Room unavailable")
            coEvery { repository.fetch() } returns Result.failure(failure)
            coEvery { repository.readCache() } returns Result.failure(storageFailure)

            // When
            val result = useCase()

            // Then
            assertSame(storageFailure, result.exceptionOrNull())
        }

    @Test
    fun `given donation options with a full disk, fresh catalog cannot be saved, expected fresh choices remain usable`() =
        runTest {
            // Given
            coEvery { repository.fetch() } returns Result.success(catalog)
            coEvery { repository.writeCache(catalog) } returns Result.failure(failure)

            // When
            val result = useCase().getOrThrow()

            // Then
            assertEquals(DonationContent(catalog, false), result)
            coVerify(exactly = 0) { repository.readCache() }
        }

    @Test
    fun `given donation options with a published empty revision, options are loaded, expected successful empty content replaces previous cache`() =
        runTest {
            // Given
            val empty = catalog.copy(groups = emptyList())
            coEvery { repository.fetch() } returns Result.success(empty)
            coEvery { repository.writeCache(empty) } returns Result.success(Unit)

            // When
            val result = useCase().getOrThrow()

            // Then
            assertEquals(DonationContent(empty, false), result)
        }

    @Test
    fun `given donation options with a saved empty revision, options are loaded, expected successful empty content without resurrecting old addresses`() =
        runTest {
            // Given
            val empty = catalog.copy(groups = emptyList())
            coEvery { repository.fetch() } returns Result.failure(failure)
            coEvery { repository.readCache() } returns Result.success(empty)

            // When
            val result = useCase().getOrThrow()

            // Then
            assertEquals(DonationContent(empty, true), result)
        }

    @Test
    fun `given donation options containing future and disabled entries, catalog is resolved, expected only supported enabled choices displayed and complete revision cached`() =
        runTest {
            // Given
            val group = catalog.groups.single()
            val published = catalog.copy(
                schemaVersion = 42, groups = listOf(
                    group.copy(isEnabled = false, id = "disabled"),
                    group.copy(id = "empty", options = emptyList()),
                    group.copy(id = "blank-network", network = ""),
                    group.copy(
                        options = listOf(
                            option,
                            option.copy(id = "blank", address = " "),
                            option.copy(id = "absent", address = null),
                            option.copy(id = "future", kind = DonationOptionKind.UNKNOWN),
                            option.copy(
                                id = "link",
                                kind = DonationOptionKind.LINK,
                                address = null,
                                url = "https://example.com/support"
                            ),
                            option.copy(
                                id = "unsafe",
                                kind = DonationOptionKind.LINK,
                                address = null,
                                url = "http://example.com"
                            ),
                            option.copy(
                                id = "missing",
                                kind = DonationOptionKind.LINK,
                                address = null,
                                url = null
                            ),
                        )
                    ),
                )
            )
            coEvery { repository.fetch() } returns Result.success(published)
            coEvery { repository.writeCache(published) } returns Result.success(Unit)

            // When
            val result = useCase().getOrThrow()

            // Then
            assertEquals(42, result.catalog.schemaVersion)
            assertEquals(listOf("network"), result.catalog.groups.map { it.id })
            assertEquals(
                listOf("wallet", "link"),
                result.catalog.groups.single().options.map { it.id })
            coVerify(exactly = 1) { repository.writeCache(published) }
        }

    @Test
    fun `given donation options during fetch, operation is cancelled, expected cancellation propagates without recovery`() =
        runTest {
            // Given
            coEvery { repository.fetch() } throws cancellation

            // When
            val error = runCatching { useCase() }.exceptionOrNull()

            // Then
            assertSame(cancellation, error)
            coVerify(exactly = 0) { repository.readCache(); repository.writeCache(any()) }
        }

    @Test
    fun `given donation options during read, operation is cancelled, expected cancellation propagates without recovery`() =
        runTest {
            // Given
            coEvery { repository.fetch() } returns Result.failure(failure)
            coEvery { repository.readCache() } throws cancellation

            // When
            val error = runCatching { useCase() }.exceptionOrNull()

            // Then
            assertSame(cancellation, error)
        }

    @Test
    fun `given donation options during write, operation is cancelled, expected cancellation propagates without recovery`() =
        runTest {
            // Given
            coEvery { repository.fetch() } returns Result.success(catalog)
            coEvery { repository.writeCache(catalog) } throws cancellation

            // When
            val error = runCatching { useCase() }.exceptionOrNull()

            // Then
            assertSame(cancellation, error)
        }

    @Test
    fun `given donation options with a mixed published revision, network goes offline after saving it, expected same eligible destinations from cache`() =
        runTest {
            // Given
            val group = catalog.groups.single().copy(
                options = listOf(option.copy(assets = listOf(DonationAsset("BTC", "btc"))))
            )
            val eligible = catalog.copy(groups = listOf(group))
            val published = eligible.copy(
                groups = eligible.groups + group.copy(
                    id = "disabled",
                    isEnabled = false
                )
            )
            coEvery { repository.fetch() } returnsMany listOf(
                Result.success(published),
                Result.failure(failure)
            )
            coEvery { repository.writeCache(published) } returns Result.success(Unit)
            coEvery { repository.readCache() } returns Result.success(published)

            // When
            val online = useCase().getOrThrow()
            val offline = useCase().getOrThrow()

            // Then
            assertEquals(eligible, online.catalog)
            assertEquals(online.copy(isCached = true), offline)
            coVerify(exactly = 1) { repository.writeCache(published) }
        }
}
