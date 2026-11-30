package com.shifthackz.aisdv1.feature.backup.di

import com.shifthackz.aisdv1.feature.backup.io.BackupFileStore
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given BackupPlatformModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = backupPlatformModule
        val expectedTypes = setOf(
            BackupFileStore::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
