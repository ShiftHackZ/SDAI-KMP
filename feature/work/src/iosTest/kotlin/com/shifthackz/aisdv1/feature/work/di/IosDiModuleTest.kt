package com.shifthackz.aisdv1.feature.work.di

import com.shifthackz.aisdv1.domain.feature.work.BackgroundTaskManager
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.feature.work.ModelDownloadManager
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.work.BackgroundWorkObserverImpl
import com.shifthackz.aisdv1.work.IosWorkExecution
import com.shifthackz.aisdv1.work.NoOpIosWorkExecution
import com.shifthackz.aisdv1.work.di.backgroundWorkModule
import com.shifthackz.aisdv1.work.di.installIosWorkExecution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import org.koin.dsl.koinApplication

class IosDiModuleTest {
    @Test
    fun `given BackgroundWorkModule Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = backgroundWorkModule
        val expectedTypes = setOf(
            IosWorkExecution::class,
            ModelDownloadManager::class,
            BackgroundWorkObserver::class,
            BackgroundWorkObserverImpl::class,
            BackgroundTaskManager::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }

    @Test
    fun `given iOS work execution the host installs an override expected only the interface exposes the new instance`() {
        // Given
        val graph = koinApplication { modules(backgroundWorkModule) }
        val execution = NoOpIosWorkExecution()

        try {
            // When
            installIosWorkExecution(graph.koin, execution)

            // Then
            assertSame(execution, graph.koin.get<IosWorkExecution>())
            assertNull(graph.koin.getOrNull(NoOpIosWorkExecution::class))
        } finally {
            graph.close()
        }
    }
}
