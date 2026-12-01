package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway

/**
 * Restricts store metadata to configured tips and preserves their display order.
 *
 * @param gateway Platform product discovery without recovery policy.
 * @author Dmitriy Moroz
 */
internal class GetTipProductsUseCaseImpl(private val gateway: IapGateway) : GetTipProductsUseCase {

    override suspend fun invoke(): Result<List<IapProduct>> =
        gateway.loadProducts(TipProducts.ids).map { products ->
            TipProducts.ids.mapNotNull { id -> products.firstOrNull { it.productId == id } }
        }
}
