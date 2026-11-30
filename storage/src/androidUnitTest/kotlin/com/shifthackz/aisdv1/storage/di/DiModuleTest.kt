package com.shifthackz.aisdv1.storage.di

import androidx.room.RoomDatabase
import com.shifthackz.aisdv1.storage.db.cache.CacheDatabase
import com.shifthackz.aisdv1.storage.db.persistent.PersistentDatabase
import com.shifthackz.aisdv1.storage.gateway.BackupStorage
import com.shifthackz.aisdv1.storage.gateway.GalleryImagePayloadReader
import com.shifthackz.aisdv1.test.di.bindingKeys
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.children
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given CacheDatabasePlatformModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = cacheDatabasePlatformModule
        val expectedTypes = setOf(
            RoomDatabase.Builder::class,
        )

        // When
        val keys = module.bindingKeys()
        val types = keys.map { it.type }.toSet()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertEquals(cacheDatabaseBuilderQualifier, keys.single().qualifier)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given PersistentDatabasePlatformModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = persistentDatabasePlatformModule
        val expectedTypes = setOf(
            GalleryImagePayloadReader::class,
            RoomDatabase.Builder::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given CacheDatabaseModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = cacheDatabaseModule
        val expectedTypes = setOf(
            CacheDatabase::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given DatabaseModule, Koin declares its bindings, expected included contract types`() {
        // Given
        val module = databaseModule
        val expectedTypes = setOf(
            CacheDatabase::class,
            PersistentDatabase::class,
            BackupStorage::class,
        )

        // When
        val types = module.children().flatMap { it.bindingTypes() }.toSet()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given PersistentDatabaseModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = persistentDatabaseModule
        val expectedTypes = setOf(
            PersistentDatabase::class,
            BackupStorage::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
