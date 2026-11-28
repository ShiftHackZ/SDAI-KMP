package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.core.mvi.diagnostics.asDiagnosticScreen
import com.shifthackz.aisdv1.core.navigation.NavigationDestination
import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import com.shifthackz.aisdv1.core.mvi.BaseMviViewModel
import com.shifthackz.aisdv1.domain.usecase.donate.FetchSupportersUseCase
import com.shifthackz.aisdv1.core.navigation.router.DonateRouter
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import com.shifthackz.aisdv1.domain.usecase.donate.FetchOrGetDonationOptionsUseCase
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

/**
 * Loads payment choices and acknowledgements independently, retaining tab selection and emitting payment actions.
 *
 * @param diagnostics Optional bounded MVI transition observer.
 * @param dispatchersProvider Runs supporter fetching on IO and publishes state on the immediate UI dispatcher.
 * @param fetchSupportersUseCase Fetches the supporter list shown on the acknowledgement page.
 * @param fetchOrGetDonationOptionsUseCase Resolves online-first payment choices with persistent fallback.
 * @param linksProvider Supplies the configured external donation destination.
 * @param router Handles back navigation from the donation screen.
 * @param onError Receives catalog or supporter failures after the corresponding loading state stops.
 *
 * @author Dmitriy Moroz
 */
class DonateViewModel(
    diagnostics: UiDiagnostics,
    private val dispatchersProvider: DispatchersProvider,
    private val fetchSupportersUseCase: FetchSupportersUseCase,
    private val fetchOrGetDonationOptionsUseCase: FetchOrGetDonationOptionsUseCase,
    private val linksProvider: LinksProvider,
    private val router: DonateRouter,
    private val onError: (Throwable) -> Unit = {},
) : BaseMviViewModel<DonateState, DonateIntent, DonateEffect>(
    diagnostics = diagnostics,
    diagnosticScreen = NavigationDestination.DONATE.asDiagnosticScreen(),
    initialState = DonateState(),
    effectDispatcher = dispatchersProvider.immediate,
) {

    private var optionsJob: Job? = null

    init {
        loadOptions()
        launch(dispatchersProvider.io) {
            runCatching { fetchSupportersUseCase() }
                .onSuccess { supporters ->
                    withContext(dispatchersProvider.immediate) {
                        updateState {
                            it.copy(
                                isLoadingSupporters = false,
                                supporters = supporters,
                            )
                        }
                    }
                }
                .onFailure { t ->
                    if (t is CancellationException || t !is Exception) throw t
                    withContext(dispatchersProvider.immediate) {
                        updateState { it.copy(isLoadingSupporters = false) }
                    }
                    onError(t)
                }
        }
    }

    private fun loadOptions() {
        if (optionsJob?.isActive == true) return
        optionsJob = launch(dispatchersProvider.io) {
            withContext(dispatchersProvider.immediate) {
                updateState { it.copy(isLoadingOptions = true) }
            }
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
                                isLoadingOptions = false,
                                hasOptionsError = true,
                                isUsingCachedOptions = false,
                                donationGroups = emptyList(),
                            )
                        }
                    }
                    onError(error)
                },
            )
        }
    }

    override fun processIntent(intent: DonateIntent) {
        when (intent) {
            DonateIntent.LaunchDonate -> emitEffect(DonateEffect.OpenUrl(linksProvider.donateUrl))
            is DonateIntent.SelectTab -> updateState { it.copy(isSupportersTab = intent.isSupporters) }
            DonateIntent.RetryOptions -> loadOptions()
            is DonateIntent.SelectOption -> {
                val option = state.value.donationGroups.flatMap { it.options }
                    .firstOrNull { it.id == intent.id } ?: return
                when (option.kind) {
                    DonationOptionKind.CRYPTO -> option.address?.let {
                        emitEffect(
                            DonateEffect.CopyAddress(
                                it
                            )
                        )
                    }

                    DonationOptionKind.LINK -> option.url?.let { emitEffect(DonateEffect.OpenUrl(it)) }
                    DonationOptionKind.UNKNOWN -> Unit
                }
            }

            DonateIntent.NavigateBack -> router.navigateBack()
        }
    }
}
