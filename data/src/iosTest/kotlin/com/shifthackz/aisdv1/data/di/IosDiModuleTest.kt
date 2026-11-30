package com.shifthackz.aisdv1.data.di

import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.data.civitai.CivitaiCredentialStore
import com.shifthackz.aisdv1.data.local.DownloadableModelFileStore
import com.shifthackz.aisdv1.data.local.IosDownloadableModelFileStore
import com.shifthackz.aisdv1.data.local.IosMnnModelFileStore
import com.shifthackz.aisdv1.data.remote.DownloadableModelFileDownloader
import com.shifthackz.aisdv1.data.remote.IosDownloadableModelFileDownloader
import com.shifthackz.aisdv1.data.repository.MnnGenerationRepositoryImpl
import com.shifthackz.aisdv1.data.validator.MnnBundleValidatorImpl
import com.shifthackz.aisdv1.domain.gateway.MediaStoreGateway
import com.shifthackz.aisdv1.domain.gateway.MnnModelStore
import com.shifthackz.aisdv1.domain.gateway.PerformanceGateway
import com.shifthackz.aisdv1.domain.repository.MnnGenerationRepository
import com.shifthackz.aisdv1.domain.repository.WakeLockRepository
import com.shifthackz.aisdv1.domain.validator.MnnBundleValidator
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given CivitaiDataPlatformModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = civitaiDataPlatformModule
        val expectedTypes = setOf(
            CivitaiCredentialStore::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }

    @Test
    fun `given DataModule Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = dataModule.single()
        val expectedTypes = setOf(
            PerformanceGateway::class,
            MnnBundleValidatorImpl::class,
            MnnBundleValidator::class,
            IosMnnModelFileStore::class,
            MnnModelStore::class,
            MnnGenerationRepositoryImpl::class,
            MnnGenerationRepository::class,
            FileProviderDescriptor::class,
            MediaStoreGateway::class,
            WakeLockRepository::class,
            IosDownloadableModelFileDownloader::class,
            DownloadableModelFileDownloader::class,
            IosDownloadableModelFileStore::class,
            DownloadableModelFileStore::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
