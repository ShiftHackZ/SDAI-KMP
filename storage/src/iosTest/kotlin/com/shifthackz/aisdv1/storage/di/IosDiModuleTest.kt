package com.shifthackz.aisdv1.storage.di

import androidx.room.RoomDatabase
import com.shifthackz.aisdv1.storage.gateway.GalleryImagePayloadReader
import com.shifthackz.aisdv1.test.di.bindingKeys
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given CacheDatabasePlatformModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = cacheDatabasePlatformModule
        val expectedTypes = setOf(
            RoomDatabase.Builder::class,
        )

        // When
        val keys = module.bindingKeys()
        val types = keys.map { it.type }.toSet()

        // Then
        assertEquals(expectedTypes, types)
        assertEquals(cacheDatabaseBuilderQualifier, keys.single().qualifier)
    }

    @Test
    fun `given PersistentDatabasePlatformModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = persistentDatabasePlatformModule
        val expectedTypes = setOf(
            GalleryImagePayloadReader::class,
            RoomDatabase.Builder::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
