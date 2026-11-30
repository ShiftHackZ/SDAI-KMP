package com.shifthackz.aisdv1.feature.appupdate.di

import com.shifthackz.aisdv1.domain.gateway.AppUpdateGateway
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.children
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given PlatformAppUpdateModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = platformAppUpdateModule()
        val expectedTypes = setOf(
            AppUpdateGateway::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given AppUpdateModule, Koin declares its bindings, expected included contract types`() {
        // Given
        val module = appUpdateModule
        val expectedTypes = setOf(
            AppUpdateGateway::class,
        )

        // When
        val types = module.children().flatMap { it.bindingTypes() }.toSet()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
