package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.mvi.BaseMviViewModel
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import com.shifthackz.aisdv1.core.mvi.diagnostics.asDiagnosticScreen
import com.shifthackz.aisdv1.core.navigation.NavigationDestination
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.domain.usecase.donate.FetchOrGetDonationOptionsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Resolves external support choices and validates destination selection independently of other tabs.
 *
 * @param diagnostics Existing bounded MVI observer.
 * @param dispatchersProvider Runs catalog resolution and publishes state on the UI dispatcher.
 * @param fetchOrGetDonationOptionsUseCase Online-first catalog policy with persistent fallback.
 * @param linksProvider Configured website destination after an uncached failure.
 * @param onError Receives original failures after visible loading feedback stops.
 * @author Dmitriy Moroz
 */
internal class DonationOptionsViewModel(
    diagnostics: UiDiagnostics,
    private val dispatchersProvider: DispatchersProvider,
    private val fetchOrGetDonationOptionsUseCase: FetchOrGetDonationOptionsUseCase,
    private val linksProvider: LinksProvider,
    private val onError: (Throwable) -> Unit = {},
) : BaseMviViewModel<DonationOptionsState, DonationOptionsIntent, DonationOptionsEffect>(
    diagnostics, NavigationDestination.DONATE.asDiagnosticScreen(), DonationOptionsState(),
    dispatchersProvider.immediate,
) {
    private var optionsJob: Job? = null

    init {
        loadOptions()
    }

    override fun processIntent(intent: DonationOptionsIntent) {
        when (intent) {
            DonationOptionsIntent.LaunchDonate -> emitEffect(
                DonationOptionsEffect.OpenUrl(
                    linksProvider.donateUrl
                )
            )

            DonationOptionsIntent.RetryOptions -> loadOptions()
            is DonationOptionsIntent.SelectOption -> {
                val option = state.value.donationGroups.flatMap { it.options }
                    .firstOrNull { it.id == intent.id } ?: return
                when (option.kind) {
                    DonationOptionKind.CRYPTO -> option.address?.let {
                        emitEffect(
                            DonationOptionsEffect.CopyAddress(it)
                        )
                    }

                    DonationOptionKind.LINK -> option.url?.let {
                        emitEffect(
                            DonationOptionsEffect.OpenUrl(
                                it
                            )
                        )
                    }

                    DonationOptionKind.UNKNOWN -> Unit
                }
            }
        }
    }

    private fun loadOptions() {
        if (optionsJob?.isActive == true) return
        optionsJob = launch(dispatchersProvider.io) {
            withContext(dispatchersProvider.immediate) { updateState { it.copy(isLoadingOptions = true) } }
            fetchOrGetDonationOptionsUseCase().fold(
                onSuccess = { content ->
                    withContext(dispatchersProvider.immediate) {
                        updateState {
                            it.copy(
                                isLoadingOptions = false,
                                hasOptionsError = false,
                                isUsingCachedOptions = content.isCached,
                                donationGroups = content.catalog.groups,
                            )
                        }
                    }
                },
                onFailure = { error ->
                    withContext(dispatchersProvider.immediate) {
                        updateState {
                            it.copy(
                                isLoadingOptions = false, hasOptionsError = true,
                                isUsingCachedOptions = false, donationGroups = emptyList(),
                            )
                        }
                    }
                    onError(error)
                },
            )
        }
    }
}
