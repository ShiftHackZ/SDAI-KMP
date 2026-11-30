package com.shifthackz.aisdv1.feature.work.di

import androidx.work.WorkerFactory
import com.shifthackz.aisdv1.domain.feature.work.BackgroundTaskManager
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.feature.work.ModelDownloadManager
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import com.shifthackz.aisdv1.work.FileGenerationWorkPayloadStore
import com.shifthackz.aisdv1.work.GenerationWorkPayloadCleanup
import com.shifthackz.aisdv1.work.GenerationWorkPayloadCleanupImpl
import com.shifthackz.aisdv1.work.GenerationWorkPayloadStore
import com.shifthackz.aisdv1.work.ModelDownloadManagerImpl
import com.shifthackz.aisdv1.work.di.SdaiWorkerFactory
import com.shifthackz.aisdv1.work.di.WorkManagerProvider
import com.shifthackz.aisdv1.work.di.backgroundWorkModule
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BackgroundWorkModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = backgroundWorkModule
        val expectedTypes = setOf(
            ModelDownloadManager::class,
            WorkerFactory::class,
            BackgroundWorkObserver::class,
            GenerationWorkPayloadCleanup::class,
            GenerationWorkPayloadStore::class,
            BackgroundTaskManager::class,
            WorkManagerProvider::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            ModelDownloadManagerImpl::class,
            SdaiWorkerFactory::class,
            GenerationWorkPayloadCleanupImpl::class,
            FileGenerationWorkPayloadStore::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
