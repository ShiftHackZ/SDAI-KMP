package com.shifthackz.aisdv1.feature.civitai.di

import com.shifthackz.aisdv1.domain.gateway.CivitaiOAuthBrowser
import com.shifthackz.aisdv1.domain.usecase.civitai.AutoUploadToCivitaiUseCase
import com.shifthackz.aisdv1.domain.usecase.civitai.SignInToCivitaiUseCase
import com.shifthackz.aisdv1.domain.usecase.civitai.UploadToCivitaiUseCase
import com.shifthackz.aisdv1.feature.civitai.AndroidCivitaiOAuthBrowser
import com.shifthackz.aisdv1.feature.civitai.CivitaiDescription
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given CivitaiPlatformModule android, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = civitaiPlatformModule
        val expectedTypes = setOf(
            CivitaiOAuthBrowser::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidCivitaiOAuthBrowser::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given CivitaiModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = civitaiModule
        val expectedTypes = setOf(
            SignInToCivitaiUseCase::class,
            CivitaiDescription::class,
            UploadToCivitaiUseCase::class,
            AutoUploadToCivitaiUseCase::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
