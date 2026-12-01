package com.shifthackz.aisdv1.presentation.donate.tipjar

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.mvi.BaseMviViewModel
import com.shifthackz.aisdv1.core.mvi.MviEffect
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import com.shifthackz.aisdv1.core.mvi.diagnostics.asDiagnosticScreen
import com.shifthackz.aisdv1.core.navigation.NavigationDestination
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.usecase.donate.GetTipProductsUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.ObserveTipTransactionsUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.PurchaseTipUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Loads support choices and acknowledges completed transactions exactly once per screen owner.
 * Submission notices remain until dismissed or another request starts; completion events do not own them.
 *
 * @param diagnostics Existing MVI transition observer.
 * @param dispatchers Thread selection for domain work and state publication.
 * @param getProducts Loads allowed store metadata without fallback prices.
 * @param purchaseTip Validates a selected tip and initiates the native payment.
 * @param observeTransactions Receives completion after deferred approval or interrupted screen lifetimes.
 * @author Dmitriy Moroz
 */
internal class TipJarViewModel(
    diagnostics: UiDiagnostics,
    private val dispatchers: DispatchersProvider,
    private val getProducts: GetTipProductsUseCase,
    private val purchaseTip: PurchaseTipUseCase,
    private val observeTransactions: ObserveTipTransactionsUseCase,
) : BaseMviViewModel<TipJarState, TipJarIntent, MviEffect>(
    diagnostics,
    NavigationDestination.DONATE.asDiagnosticScreen(),
    TipJarState(),
    dispatchers.immediate,
) {
    private var productsJob: Job? = null
    private val acknowledgedTransactions = mutableSetOf<String>()

    init {
        launch(dispatchers.immediate) {
            observeTransactions().collect { transaction ->
                acknowledge(transaction.transactionId)
            }
        }
        loadProducts()
    }

    override fun processIntent(intent: TipJarIntent) {
        when (intent) {
            TipJarIntent.Retry -> loadProducts()
            TipJarIntent.DismissNotice -> updateState { it.copy(hasPendingNotice = false) }
            is TipJarIntent.Purchase -> purchase(intent.productId)
        }
    }

    private fun loadProducts() {
        if (productsJob?.isActive == true) return
        productsJob = launch(dispatchers.immediate) {
            updateState { it.copy(isLoading = true) }
            val result = withContext(dispatchers.io) { getProducts() }
            result.fold(
                onSuccess = { products ->
                    updateState {
                        it.copy(
                            products = products,
                            isLoading = false,
                            hasError = false,
                        )
                    }
                },
                onFailure = { updateState { it.copy(isLoading = false, hasError = true) } },
            )
        }
    }

    private fun purchase(productId: String) {
        if (state.value.isLoading || state.value.isPurchasing || state.value.products.none { it.productId == productId }) return
        updateState {
            it.copy(
                isPurchasing = true,
                hasError = false,
                hasCompletedTip = false,
                hasPendingNotice = false
            )
        }
        launch(dispatchers.immediate) {
            val result = withContext(dispatchers.io) { purchaseTip(productId) }
            updateState { it.copy(isPurchasing = false) }
            result.fold(
                onSuccess = { payment ->
                    when (payment.status) {
                        IapPurchaseStatus.COMPLETED -> acknowledge(payment.transactionId)

                        IapPurchaseStatus.PENDING -> updateState {
                            it.copy(hasPendingNotice = true)
                        }

                        IapPurchaseStatus.CANCELLED -> Unit
                        IapPurchaseStatus.UNSUPPORTED -> updateState { it.copy(hasError = true) }
                    }
                },
                onFailure = { updateState { it.copy(hasError = true) } },
            )
        }
    }

    private fun acknowledge(transactionId: String) {
        if (acknowledgedTransactions.add(transactionId)) {
            updateState {
                it.copy(
                    hasCompletedTip = true,
                    hasError = false
                )
            }
        }
    }
}
