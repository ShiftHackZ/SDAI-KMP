package com.shifthackz.aisdv1.data.di

import com.shifthackz.aisdv1.data.civitai.CivitaiCredentialStore
import com.shifthackz.aisdv1.data.export.MediaStoreImageFormatResolver
import com.shifthackz.aisdv1.data.export.MediaStoreImageFormatResolverImpl
import com.shifthackz.aisdv1.data.gateway.DatabaseClearGatewayImpl
import com.shifthackz.aisdv1.data.local.AndroidDownloadableModelFileStore
import com.shifthackz.aisdv1.data.local.AndroidMnnBundleFileSystem
import com.shifthackz.aisdv1.data.local.AndroidMnnModelFileStore
import com.shifthackz.aisdv1.data.local.DownloadableModelFileStore
import com.shifthackz.aisdv1.data.local.SwarmUiModelsLocalDataSource
import com.shifthackz.aisdv1.data.preference.KeyValueStore
import com.shifthackz.aisdv1.data.remote.AndroidDownloadableModelFileDownloader
import com.shifthackz.aisdv1.data.remote.DownloadableModelFileDownloader
import com.shifthackz.aisdv1.data.repository.LocalDiffusionGenerationRepositoryImpl
import com.shifthackz.aisdv1.data.repository.MediaPipeGenerationRepositoryImpl
import com.shifthackz.aisdv1.data.repository.MnnGenerationRepositoryImpl
import com.shifthackz.aisdv1.data.repository.SwarmUiModelsRepositoryImpl
import com.shifthackz.aisdv1.data.validator.MnnBundleValidatorImpl
import com.shifthackz.aisdv1.domain.datasource.CivitaiRemoteDataSource
import com.shifthackz.aisdv1.domain.datasource.CivitaiUploadLocalDataSource
import com.shifthackz.aisdv1.domain.datasource.SwarmUiModelsDataSource
import com.shifthackz.aisdv1.domain.gateway.DatabaseClearGateway
import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import com.shifthackz.aisdv1.domain.gateway.MediaStoreGateway
import com.shifthackz.aisdv1.domain.gateway.MnnBundleFileSystem
import com.shifthackz.aisdv1.domain.gateway.MnnModelStore
import com.shifthackz.aisdv1.domain.gateway.PerformanceGateway
import com.shifthackz.aisdv1.domain.gateway.backup.BackupExportStateStore
import com.shifthackz.aisdv1.domain.gateway.backup.BackupPreferencesGateway
import com.shifthackz.aisdv1.domain.preference.ConfigurationStore
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.preference.SessionPreference
import com.shifthackz.aisdv1.domain.repository.CivitaiRepository
import com.shifthackz.aisdv1.domain.repository.CivitaiUploadHistoryRepository
import com.shifthackz.aisdv1.domain.repository.DonationRepository
import com.shifthackz.aisdv1.domain.repository.ImageProcessingRepository
import com.shifthackz.aisdv1.domain.repository.LocalDiffusionGenerationRepository
import com.shifthackz.aisdv1.domain.repository.MediaPipeGenerationRepository
import com.shifthackz.aisdv1.domain.repository.MnnGenerationRepository
import com.shifthackz.aisdv1.domain.repository.NetworkUsageRepository
import com.shifthackz.aisdv1.domain.repository.SwarmUiModelsRepository
import com.shifthackz.aisdv1.domain.repository.WakeLockRepository
import com.shifthackz.aisdv1.domain.validator.MnnBundleValidator
import com.shifthackz.aisdv1.network.client.ConnectionTimeoutProvider
import com.shifthackz.aisdv1.network.client.GenerationTimeoutProvider
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given DataModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = dataModule.single()
        val expectedTypes = setOf(
            PerformanceGateway::class,
            DatabaseClearGateway::class,
            MediaStoreImageFormatResolver::class,
            MediaStoreGateway::class,
            WakeLockRepository::class,
            MnnBundleFileSystem::class,
            MnnBundleValidator::class,
            MnnModelStore::class,
            MnnGenerationRepository::class,
            DownloadableModelFileDownloader::class,
            DownloadableModelFileStore::class,
            LocalDiffusionGenerationRepository::class,
            MediaPipeGenerationRepository::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            DatabaseClearGatewayImpl::class,
            MediaStoreImageFormatResolverImpl::class,
            AndroidMnnBundleFileSystem::class,
            MnnBundleValidatorImpl::class,
            AndroidMnnModelFileStore::class,
            MnnGenerationRepositoryImpl::class,
            AndroidDownloadableModelFileDownloader::class,
            AndroidDownloadableModelFileStore::class,
            LocalDiffusionGenerationRepositoryImpl::class,
            MediaPipeGenerationRepositoryImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given CivitaiDataPlatformModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = civitaiDataPlatformModule
        val expectedTypes = setOf(
            CivitaiCredentialStore::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given CivitaiDataModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = civitaiDataModule
        val expectedTypes = setOf(
            CivitaiRemoteDataSource::class,
            CivitaiUploadLocalDataSource::class,
            CivitaiUploadHistoryRepository::class,
            CivitaiRepository::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given DataCoreModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = coreDataModule
        val expectedTypes = setOf(
            DonationRepository::class,
            ImageProcessingRepository::class,
            NetworkUsageRepository::class,
            GalleryReadGateway::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given PreferenceDataModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = preferenceDataModule
        val expectedTypes = setOf(
            BackupExportStateStore::class,
            BackupPreferencesGateway::class,
            KeyValueStore::class,
            ConnectionTimeoutProvider::class,
            GenerationTimeoutProvider::class,
            PreferenceManager::class,
            ConfigurationStore::class,
            SessionPreference::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given SwarmUiModelsDataModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = swarmUiModelsDataModule
        val expectedTypes = setOf(
            SwarmUiModelsDataSource.Local::class,
            SwarmUiModelsRepository::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            SwarmUiModelsLocalDataSource::class,
            SwarmUiModelsRepositoryImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
