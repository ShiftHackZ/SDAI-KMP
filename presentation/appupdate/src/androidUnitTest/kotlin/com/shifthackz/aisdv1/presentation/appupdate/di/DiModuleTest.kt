package com.shifthackz.aisdv1.presentation.appupdate.di

import com.shifthackz.aisdv1.presentation.appupdate.AppUpdateLaunchState
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given AppUpdatePresentationModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = appUpdatePresentationModule
        val expectedTypes = setOf(
            AppUpdateLaunchState::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
