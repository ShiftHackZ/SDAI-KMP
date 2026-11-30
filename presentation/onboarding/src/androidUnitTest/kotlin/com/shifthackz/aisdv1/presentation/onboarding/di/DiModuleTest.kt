package com.shifthackz.aisdv1.presentation.onboarding.di

import com.shifthackz.aisdv1.presentation.onboarding.OnBoardingViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given OnboardingViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = onboardingViewModelModule
        val expectedTypes = setOf(
            OnBoardingViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
