package com.shifthackz.aisdv1.data.mappers

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import com.shifthackz.aisdv1.data.donate.DonationFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks version-transparent mapping, exact destination fields and lossless empty revisions.
 *
 * @author Dmitriy Moroz
 */
class DonationMappersTest {
    @Test
    fun `given donation raw mapper with grouped choices, response is mapped, expected all domain fields retained`() =
        runTest {
            // Given
            val raw = DonationFixtures.raw

            // When
            val result = raw.mapRawToDomain()

            // Then
            assertEquals(DonationFixtures.catalog, result)
        }

    @Test
    fun `given donation raw mapper with future kinds and blank metadata, response is mapped, expected direct typed mapping without manual validation`() =
        runTest {
            // Given
            val group = DonationFixtures.raw.groups.first()
            val option = group.options.first().copy(kind = "future", id = "", label = "")
            val raw = DonationFixtures.raw.copy(
                schemaVersion = -1,
                groups = listOf(group.copy(id = "", title = "", options = listOf(option)))
            )

            // When
            val result = raw.mapRawToDomain()

            // Then
            assertEquals(-1, result.schemaVersion)
            assertEquals("", result.groups.single().id)
            assertEquals(DonationOptionKind.UNKNOWN, result.groups.single().options.single().kind)
        }

    @Test
    fun `given donation storage mapper with empty groups and optional fields, catalog is persisted and restored, expected lossless ordered revision`() =
        runTest {
            // Given
            val catalog = DonationFixtures.catalog

            // When
            val rows = catalog.mapDomainToEntity()
            val restored = rows.mapEntityToDomain()

            // Then
            assertEquals(DonationFixtures.snapshot, rows)
            assertEquals(catalog, restored)
        }

    @Test
    fun `given donation storage mapper with empty publication, snapshot is round tripped, expected marker without destinations`() =
        runTest {
            // Given
            val empty = DonationFixtures.catalog.copy(groups = emptyList())

            // When
            val rows = empty.mapDomainToEntity()
            val restored = rows.mapEntityToDomain()

            // Then
            assertEquals(1, rows.catalog.id)
            assertEquals(empty, restored)
            assertEquals(emptyList<Any>(), rows.options)
            assertEquals(emptyList<Any>(), rows.assets)
        }

    @Test
    fun `given donation storage mapper with empty option assets, snapshot is restored, expected safe empty child collections`() =
        runTest {
            // Given
            val snapshot =
                DonationFixtures.snapshot.copy(options = emptyList(), assets = emptyList())

            // When
            val result = snapshot.mapEntityToDomain()

            // Then
            assertEquals(2, result.groups.size)
            assertEquals(emptyList<Any>(), result.groups.first().options)
        }
}
