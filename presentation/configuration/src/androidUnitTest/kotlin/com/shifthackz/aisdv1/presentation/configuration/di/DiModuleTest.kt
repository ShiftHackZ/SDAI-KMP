package com.shifthackz.aisdv1.presentation.configuration.di

import com.shifthackz.aisdv1.presentation.configuration.loader.ConfigurationLoaderViewModel
import com.shifthackz.aisdv1.presentation.configuration.modal.download.DownloadDialogViewModel
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupViewModel
import com.shifthackz.aisdv1.presentation.configuration.upscaler.UpscalerSetupViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given ConfigurationViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = configurationViewModelModule
        val expectedTypes = setOf(
            UpscalerSetupViewModel::class,
            ConfigurationLoaderViewModel::class,
            DownloadDialogViewModel::class,
            ServerSetupViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
