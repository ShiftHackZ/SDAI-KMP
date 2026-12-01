package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import kotlinx.coroutines.flow.filter

/**
 * Keeps payment acknowledgement restricted to completed, identifiable support transactions.
 *
 * @param gateway Application-owned platform transaction source.
 * @author Dmitriy Moroz
 */
internal class ObserveTipTransactionsUseCaseImpl(private val gateway: IapGateway) :
    ObserveTipTransactionsUseCase {
    override fun invoke() = gateway.observeTransactions().filter {
        it.productId in TipProducts.ids && it.transactionId.isNotBlank()
    }
}
