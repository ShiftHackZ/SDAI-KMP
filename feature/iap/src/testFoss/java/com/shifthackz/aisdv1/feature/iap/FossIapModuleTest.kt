package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.di.iapModule
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

/**
 * Checks the FOSS distribution uses the common unsupported store contract without a BillingClient.
 *
 * @author Dmitriy Moroz
 */
class FossIapModuleTest {
    @Test
    fun `given the FOSS IAP graph, discovery and purchase are requested, expected unsupported without emitting a transaction`() =
        runTest {
            // Given
            val graph = koinApplication { modules(iapModule) }
            val gateway = graph.koin.get<IapGateway>()

            try {
                // When
                val products = gateway.loadProducts(TipProducts.ids)
                val purchase = gateway.purchase(TipProducts.ids.first()).getOrThrow()

                // Then
                assertTrue(gateway is NoOpIapGateway)
                assertTrue(products.exceptionOrNull() is UnsupportedOperationException)
                assertEquals(IapPurchaseStatus.UNSUPPORTED, purchase.status)
                assertTrue(gateway.observeTransactions().toList().isEmpty())
            } finally {
                graph.close()
            }
        }
}
