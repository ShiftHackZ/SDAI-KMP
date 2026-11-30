package com.shifthackz.aisdv1.presentation.generation.di

import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImagePlatformActions
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageViewModel
import com.shifthackz.aisdv1.presentation.generation.modal.embedding.EmbeddingViewModel
import com.shifthackz.aisdv1.presentation.generation.modal.extras.ExtrasViewModel
import com.shifthackz.aisdv1.presentation.generation.modal.tag.EditTagViewModel
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageViewModel
import com.shifthackz.aisdv1.presentation.generation.upscaler.UpscalerFormViewModel
import com.shifthackz.aisdv1.presentation.generation.upscaler.UpscalerViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given GenerationCoreModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = generationCoreModule
        val expectedTypes = setOf(
            ImageToImagePlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given GenerationViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = generationViewModelModule
        val expectedTypes = setOf(
            UpscalerFormViewModel::class,
            UpscalerViewModel::class,
            ExtrasViewModel::class,
            EmbeddingViewModel::class,
            EditTagViewModel::class,
            TextToImageViewModel::class,
            ImageToImageViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
