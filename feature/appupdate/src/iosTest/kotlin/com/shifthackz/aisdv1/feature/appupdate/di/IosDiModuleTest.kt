package com.shifthackz.aisdv1.feature.appupdate.di

import com.shifthackz.aisdv1.domain.gateway.AppUpdateGateway
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given PlatformAppUpdateModule Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = platformAppUpdateModule()
        val expectedTypes = setOf(
            AppUpdateGateway::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
