package com.shifthackz.aisdv1.presentation.civitai.di

import com.shifthackz.aisdv1.presentation.civitai.history.CivitaiHistoryViewModel
import com.shifthackz.aisdv1.presentation.civitai.settings.CivitaiViewModel
import com.shifthackz.aisdv1.presentation.civitai.upload.CivitaiUploadViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given CivitaiPresentationModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = civitaiPresentationModule
        val expectedTypes = setOf(
            CivitaiViewModel::class,
            CivitaiHistoryViewModel::class,
            CivitaiUploadViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
