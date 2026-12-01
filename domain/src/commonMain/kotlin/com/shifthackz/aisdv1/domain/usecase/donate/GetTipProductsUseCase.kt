package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapProduct

/**
 * Loads available support products in configured display order.
 *
 * @author Dmitriy Moroz
 */
interface GetTipProductsUseCase {
    /**
     * Loads available support products in configured display order.
     *
     * @return Store outcome with failures preserved.
     * @author Dmitriy Moroz
     */
    suspend operator fun invoke(): Result<List<IapProduct>>
}
