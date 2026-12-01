package com.shifthackz.aisdv1.presentation.donate.supporters

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.mvi.BaseMviViewModel
import com.shifthackz.aisdv1.core.mvi.MviIntent
import com.shifthackz.aisdv1.core.mvi.MviEffect
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import com.shifthackz.aisdv1.core.mvi.diagnostics.asDiagnosticScreen
import com.shifthackz.aisdv1.core.navigation.NavigationDestination
import com.shifthackz.aisdv1.domain.usecase.donate.FetchSupportersUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

/**
 * Loads acknowledgements independently, retaining the existing empty result UI on failure and preserving cancellation.
 *
 * @param diagnostics Existing bounded MVI observer.
 * @param dispatchersProvider Runs fetching and UI state publication on the configured dispatchers.
 * @param fetchSupportersUseCase Published acknowledgements source.
 * @author Dmitriy Moroz
 */
internal class SupportersViewModel(
    diagnostics: UiDiagnostics,
    private val dispatchersProvider: DispatchersProvider,
    private val fetchSupportersUseCase: FetchSupportersUseCase,
) : BaseMviViewModel<SupportersState, MviIntent, MviEffect>(
    diagnostics, NavigationDestination.DONATE.asDiagnosticScreen(), SupportersState(),
    dispatchersProvider.immediate,
) {
    init {
        launch(dispatchersProvider.immediate) {
            try {
                val supporters = withContext(dispatchersProvider.io) { fetchSupportersUseCase() }
                updateState { it.copy(isLoadingSupporters = false, supporters = supporters) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                updateState { it.copy(isLoadingSupporters = false) }
            }
        }
    }

    override fun processIntent(intent: MviIntent) = Unit
}
