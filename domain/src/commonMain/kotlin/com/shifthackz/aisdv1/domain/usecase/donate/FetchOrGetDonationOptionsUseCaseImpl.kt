package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.domain.entity.DonationContent
import com.shifthackz.aisdv1.domain.repository.DonationRepository

/**
 * Applies online-first recovery and payment availability rules without hiding repository failures.
 *
 * @param repository Independent access to published and persisted catalog revisions.
 * @author Dmitriy Moroz
 */
internal class FetchOrGetDonationOptionsUseCaseImpl(
    private val repository: DonationRepository,
) : FetchOrGetDonationOptionsUseCase {

    override suspend fun invoke(): Result<DonationContent> {
        val catalog = repository.fetch().getOrElse { failure ->
            val cached = repository.readCache().getOrElse { return Result.failure(it) }
                ?: return Result.failure(failure)
            return Result.success(DonationContent(cached.availableChoices(), isCached = true))
        }
        // Fresh payment choices remain usable if saving the offline revision fails.
        repository.writeCache(catalog)
        return Result.success(DonationContent(catalog.availableChoices(), isCached = false))
    }

    /**
     * Keeps supported destinations from enabled groups without changing the persisted publication.
     *
     * @author Dmitriy Moroz
     */
    private fun DonationCatalog.availableChoices(): DonationCatalog =
        copy(groups = groups.filter { it.isEnabled }.map { group ->
            group.copy(options = group.options.filter { option ->
                when (option.kind) {
                    DonationOptionKind.CRYPTO -> group.network.isNotBlank() && !option.address.isNullOrBlank()
                    DonationOptionKind.LINK -> option.url?.startsWith("https://") == true
                    DonationOptionKind.UNKNOWN -> false
                }
            })
        }.filter { it.options.isNotEmpty() })
}
