package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.DonationContent

/**
 * Downloads current payment choices first and falls back to a saved revision only on failure.
 *
 * @author Dmitriy Moroz
 */
interface FetchOrGetDonationOptionsUseCase {
    /**
     * Returns enabled, supported choices and their cache status, or a failure if no usable revision exists.
     * A successful empty publication replaces previous destinations. Cache write failures do not discard
     * fresh content. Cancellation and fatal errors propagate.
     *
     * @author Dmitriy Moroz
     */
    suspend operator fun invoke(): Result<DonationContent>
}
