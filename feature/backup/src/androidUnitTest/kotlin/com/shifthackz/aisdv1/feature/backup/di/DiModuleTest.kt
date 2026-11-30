package com.shifthackz.aisdv1.feature.backup.di

import com.shifthackz.aisdv1.domain.gateway.GenerationRestoreGate
import com.shifthackz.aisdv1.domain.usecase.backup.CreateBackupUseCase
import com.shifthackz.aisdv1.domain.usecase.backup.RestoreBackupUseCase
import com.shifthackz.aisdv1.feature.backup.codec.BackupArchiveCodec
import com.shifthackz.aisdv1.feature.backup.io.BackupFileStore
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BackupPlatformModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = backupPlatformModule
        val expectedTypes = setOf(
            BackupFileStore::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given BackupModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = backupModule
        val expectedTypes = setOf(
            BackupArchiveCodec::class,
            CreateBackupUseCase::class,
            RestoreBackupUseCase::class,
            GenerationRestoreGate::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
