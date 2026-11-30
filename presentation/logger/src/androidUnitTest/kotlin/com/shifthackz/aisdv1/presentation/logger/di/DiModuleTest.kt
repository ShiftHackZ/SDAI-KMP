package com.shifthackz.aisdv1.presentation.logger.di

import com.shifthackz.aisdv1.presentation.logger.AndroidLogReader
import com.shifthackz.aisdv1.presentation.logger.AndroidLoggerPlatformActions
import com.shifthackz.aisdv1.presentation.logger.LogReader
import com.shifthackz.aisdv1.presentation.logger.LoggerPlatformActions
import com.shifthackz.aisdv1.presentation.logger.LoggerViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given LoggerUiUtilsModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = loggerUiUtilsModule
        val expectedTypes = setOf(
            LogReader::class,
            LoggerPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidLogReader::class,
            AndroidLoggerPlatformActions::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given LoggerCoreModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = loggerCoreModule
        val expectedTypes = setOf(
            LogReader::class,
            LoggerPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given LoggerViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = loggerViewModelModule
        val expectedTypes = setOf(
            LoggerViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
