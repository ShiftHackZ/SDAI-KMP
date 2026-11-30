package com.shifthackz.aisdv1.presentation.blog.di

import com.shifthackz.aisdv1.presentation.blog.detail.share.BlogPlatformActions
import com.shifthackz.aisdv1.presentation.blog.detail.share.blogPlatformModule
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given BlogPlatformModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = blogPlatformModule
        val expectedTypes = setOf(
            BlogPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
