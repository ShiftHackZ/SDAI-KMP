package com.shifthackz.aisdv1.presentation.gallery.di

import com.shifthackz.aisdv1.presentation.gallery.detail.AndroidGalleryDetailPlatformActions
import com.shifthackz.aisdv1.presentation.gallery.detail.GalleryDetailContentCache
import com.shifthackz.aisdv1.presentation.gallery.detail.GalleryDetailPlatformActions
import com.shifthackz.aisdv1.presentation.gallery.detail.GalleryDetailViewModel
import com.shifthackz.aisdv1.presentation.gallery.list.AndroidGalleryPlatformActions
import com.shifthackz.aisdv1.presentation.gallery.list.GalleryExportService
import com.shifthackz.aisdv1.presentation.gallery.list.GalleryExporter
import com.shifthackz.aisdv1.presentation.gallery.list.GalleryPlatformActions
import com.shifthackz.aisdv1.presentation.gallery.list.GalleryViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given GalleryUiUtilsModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = galleryUiUtilsModule
        val expectedTypes = setOf(
            GalleryExportService::class,
            GalleryPlatformActions::class,
            GalleryDetailPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            GalleryExporter::class,
            AndroidGalleryPlatformActions::class,
            AndroidGalleryDetailPlatformActions::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given GalleryCoreModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = galleryCoreModule
        val expectedTypes = setOf(
            GalleryDetailContentCache::class,
            GalleryExportService::class,
            GalleryPlatformActions::class,
            GalleryDetailPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given GalleryViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = galleryViewModelModule
        val expectedTypes = setOf(
            GalleryViewModel::class,
            GalleryDetailViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
