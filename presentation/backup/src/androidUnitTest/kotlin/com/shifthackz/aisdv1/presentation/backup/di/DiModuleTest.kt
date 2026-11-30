package com.shifthackz.aisdv1.presentation.backup.di

import com.shifthackz.aisdv1.domain.gateway.backup.BackupChangesGateway
import com.shifthackz.aisdv1.presentation.backup.BackupViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BackupViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = backupViewModelModule
        val expectedTypes = setOf(
            BackupChangesGateway::class,
            BackupViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
