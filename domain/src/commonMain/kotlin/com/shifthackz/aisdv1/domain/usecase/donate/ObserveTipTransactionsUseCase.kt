package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapTransaction
import kotlinx.coroutines.flow.Flow

/**
 * Observes completed support payments while excluding unrelated store products.
 *
 * @author Dmitriy Moroz
 */
interface ObserveTipTransactionsUseCase {
    /**
     * Observes completed support payments while excluding unrelated store products.
     *
     * @return Completed support payment events.
     * @author Dmitriy Moroz
     */
    operator fun invoke(): Flow<IapTransaction>
}
