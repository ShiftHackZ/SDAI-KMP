package com.shifthackz.aisdv1.presentation.components.di

import com.shifthackz.aisdv1.presentation.components.core.AndroidGenerationPlatformServices
import com.shifthackz.aisdv1.presentation.components.core.GenerationFormUpdateEvent
import com.shifthackz.aisdv1.presentation.components.core.GenerationPlatformServices
import com.shifthackz.aisdv1.presentation.components.image.ImageSaver
import com.shifthackz.aisdv1.presentation.components.image.ImageSharer
import com.shifthackz.aisdv1.presentation.components.modal.history.InputHistoryViewModel
import com.shifthackz.aisdv1.presentation.components.platform.StorageUsageFileSystem
import com.shifthackz.aisdv1.presentation.components.service.storage.StorageUsageObserver
import com.shifthackz.aisdv1.presentation.components.theme.global.AiSdAppThemeViewModel
import com.shifthackz.aisdv1.presentation.components.utils.OriginalImageFileExporter
import com.shifthackz.aisdv1.presentation.components.utils.ReportProblemEmailComposer
import com.shifthackz.aisdv1.presentation.components.widget.connectivity.ConnectivityViewModel
import com.shifthackz.aisdv1.presentation.components.widget.engine.EngineSelectionViewModel
import com.shifthackz.aisdv1.presentation.components.widget.image.GalleryImageDecoder
import com.shifthackz.aisdv1.presentation.components.widget.image.GalleryImageLoader
import com.shifthackz.aisdv1.presentation.components.widget.image.GalleryMemoryBudget
import com.shifthackz.aisdv1.presentation.components.widget.image.OriginalImageLoader
import com.shifthackz.aisdv1.presentation.components.widget.work.BackgroundWorkViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given ComponentsUiUtilsModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = componentsUiUtilsModule
        val expectedTypes = setOf(
            OriginalImageFileExporter::class,
            ReportProblemEmailComposer::class,
            StorageUsageFileSystem::class,
            GenerationPlatformServices::class,
            ImageSaver::class,
            ImageSharer::class,
            GenerationFormUpdateEvent::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidGenerationPlatformServices::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given ComponentsCoreModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = componentsCoreModule
        val expectedTypes = setOf(
            GalleryImageDecoder::class,
            OriginalImageLoader::class,
            GalleryImageLoader::class,
            GenerationPlatformServices::class,
            ImageSaver::class,
            ImageSharer::class,
            GalleryMemoryBudget::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given ComponentsViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = componentsViewModelModule
        val expectedTypes = setOf(
            StorageUsageObserver::class,
            InputHistoryViewModel::class,
            AiSdAppThemeViewModel::class,
            EngineSelectionViewModel::class,
            ConnectivityViewModel::class,
            BackgroundWorkViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
