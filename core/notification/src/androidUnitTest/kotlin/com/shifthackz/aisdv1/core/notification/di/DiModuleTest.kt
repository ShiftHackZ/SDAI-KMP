package com.shifthackz.aisdv1.core.notification.di

import com.shifthackz.aisdv1.core.notification.PushNotificationManager
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given NotificationModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = notificationModule
        val expectedTypes = setOf(
            PushNotificationManager::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
