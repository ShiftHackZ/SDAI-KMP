package com.shifthackz.aisdv1.presentation.blog.di

import com.shifthackz.aisdv1.presentation.blog.detail.BlogDetailViewModel
import com.shifthackz.aisdv1.presentation.blog.detail.share.BlogPlatformActions
import com.shifthackz.aisdv1.presentation.blog.detail.share.blogPlatformModule
import com.shifthackz.aisdv1.presentation.blog.list.BlogViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BlogPlatformModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = blogPlatformModule
        val expectedTypes = setOf(
            BlogPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given BlogViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = blogViewModelModule
        val expectedTypes = setOf(
            BlogViewModel::class,
            BlogDetailViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
