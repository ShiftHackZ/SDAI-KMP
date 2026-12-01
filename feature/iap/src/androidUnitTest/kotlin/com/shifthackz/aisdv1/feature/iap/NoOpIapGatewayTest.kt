package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.di.iapModule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

class NoOpIapGatewayTest {
    @Test
    fun `given Android IAP graph, store operations are requested, expected unsupported without simulated success`() =
        runTest {
            // Given
            val application = koinApplication { modules(iapModule) }
            val gateway = application.koin.get<IapGateway>()

            // When
            val products = gateway.loadProducts(TipProducts.ids)
            val result = gateway.purchase(TipProducts.ids.first()).getOrThrow()

            // Then
            assertTrue(products.exceptionOrNull() is UnsupportedOperationException)
            assertEquals(IapPurchaseStatus.UNSUPPORTED, result.status)
            application.close()
        }
}
