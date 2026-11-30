package com.shifthackz.aisdv1.core.validation.di

import com.shifthackz.aisdv1.core.validation.common.CommonStringValidator
import com.shifthackz.aisdv1.core.validation.common.CommonStringValidatorImpl
import com.shifthackz.aisdv1.core.validation.dimension.DimensionValidator
import com.shifthackz.aisdv1.core.validation.path.FilePathValidator
import com.shifthackz.aisdv1.core.validation.path.FilePathValidatorImpl
import com.shifthackz.aisdv1.core.validation.seed.SeedValidator
import com.shifthackz.aisdv1.core.validation.url.UrlValidator
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

class DiModuleTest {
    @Test
    fun `given ValidatorsModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = validatorsModule
        val expectedTypes = setOf(
            DimensionValidator::class,
            UrlValidator::class,
            CommonStringValidator::class,
            FilePathValidator::class,
            SeedValidator::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            CommonStringValidatorImpl::class,
            FilePathValidatorImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given seed validators, Koin resolves each qualifier, expected only interface lookups`() {
        // Given
        val application = koinApplication { modules(validatorsModule) }
        val qualifiers = listOf(
            null,
            easyDiffusionSeedValidatorQualifier,
            mnnSeedValidatorQualifier,
            nativeSeedValidatorQualifier
        )
        try {
            // When
            val validators = qualifiers.associateWith { application.koin.get<SeedValidator>(it) }

            // Then
            validators.forEach { (qualifier, validator) ->
                assertNull(application.koin.getOrNull(validator::class, qualifier))
            }
        } finally {
            application.close()
        }
    }
}
