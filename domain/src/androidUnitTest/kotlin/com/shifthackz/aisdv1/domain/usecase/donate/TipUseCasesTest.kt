package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TipUseCasesTest {
    private val id = TipProducts.ids.first()

    @Test
    fun `given tip discovery, partial unordered store metadata arrives, expected only configured ordered products`() =
        runTest {
            // Given
            val gateway = FakeGateway()
            val small = IapProduct(id, "Small", "Support", "€1.19")
            val large = small.copy(productId = TipProducts.ids.last(), formattedPrice = "€9.99")
            gateway.products =
                Result.success(listOf(large, small.copy(productId = "foreign"), small))

            // When
            val result = GetTipProductsUseCaseImpl(gateway)()

            // Then
            assertEquals(listOf(small, large), result.getOrThrow())
            assertEquals(TipProducts.ids, gateway.requestedIds)
        }

    @Test
    fun `given tip discovery, store fails, expected original failure without fallback`() = runTest {
        // Given
        val gateway = FakeGateway()
        val failure = IllegalStateException("Store offline")
        gateway.products = Result.failure(failure)

        // When
        val result = GetTipProductsUseCaseImpl(gateway)()

        // Then
        assertSame(failure, result.exceptionOrNull())
    }

    @Test
    fun `given tip purchase, unknown product is selected, expected gateway is never charged`() =
        runTest {
            // Given
            val gateway = FakeGateway()

            // When
            val result = PurchaseTipUseCaseImpl(gateway)("foreign")

            // Then
            assertTrue(result.isFailure)
            assertEquals(0, gateway.purchaseCount)
        }

    @Test
    fun `given tip purchase, supported store outcomes arrive, expected each status is preserved`() =
        runTest {
            // Given
            val gateway = FakeGateway()
            val useCase = PurchaseTipUseCaseImpl(gateway)

            // When
            val results = IapPurchaseStatus.entries.map { status ->
                gateway.payment = Result.success(
                    IapPurchaseResult(
                        status,
                        id,
                        if (status == IapPurchaseStatus.COMPLETED) "tx" else ""
                    )
                )
                useCase(id).getOrThrow()
            }

            // Then
            assertEquals(IapPurchaseStatus.entries, results.map { it.status })
        }

    @Test
    fun `given tip purchase, store returns wrong product or missing transaction, expected invalid completion fails`() =
        runTest {
            // Given
            val gateway = FakeGateway()
            val useCase = PurchaseTipUseCaseImpl(gateway)

            // When
            gateway.payment =
                Result.success(IapPurchaseResult(IapPurchaseStatus.COMPLETED, "foreign", "tx"))
            val wrongProduct = useCase(id)
            gateway.payment = Result.success(IapPurchaseResult(IapPurchaseStatus.COMPLETED, id))
            val missingId = useCase(id)

            // Then
            assertTrue(wrongProduct.isFailure)
            assertTrue(missingId.isFailure)
        }

    @Test
    fun `given tip transaction observation, foreign and incomplete events arrive, expected only identifiable tips`() =
        runTest {
            // Given
            val valid = IapTransaction(id, "tx")
            val gateway = FakeGateway()
            gateway.events =
                listOf(valid, IapTransaction("foreign", "other"), IapTransaction(id, ""))

            // When
            val events = ObserveTipTransactionsUseCaseImpl(gateway)().toList()

            // Then
            assertEquals(listOf(valid), events)
        }

    private class FakeGateway : IapGateway {
        var products: Result<List<IapProduct>> = Result.success(emptyList())
        var payment =
            Result.success(IapPurchaseResult(IapPurchaseStatus.CANCELLED, TipProducts.ids.first()))
        var events = emptyList<IapTransaction>()
        var requestedIds = emptyList<String>()
        var purchaseCount = 0
        override suspend fun loadProducts(productIds: List<String>): Result<List<IapProduct>> {
            requestedIds = productIds
            return products
        }

        override suspend fun purchase(productId: String): Result<IapPurchaseResult> {
            purchaseCount++
            return payment
        }

        override fun observeTransactions() = events.asFlow()
    }
}
