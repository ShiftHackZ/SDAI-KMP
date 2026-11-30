package com.shifthackz.aisdv1.core.imageprocessing.di

import com.shifthackz.aisdv1.core.imageprocessing.Base64EncodingConverter
import com.shifthackz.aisdv1.core.imageprocessing.Base64ToBitmapConverter
import com.shifthackz.aisdv1.core.imageprocessing.BitmapToBase64Converter
import com.shifthackz.aisdv1.core.imageprocessing.ImageDownscaler
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given ImageProcessingModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = imageProcessingModule
        val expectedTypes = setOf(
            Base64EncodingConverter::class,
            Base64ToBitmapConverter::class,
            BitmapToBase64Converter::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given ImageDownscalingModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = imageDownscalingModule
        val expectedTypes = setOf(
            ImageDownscaler::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
