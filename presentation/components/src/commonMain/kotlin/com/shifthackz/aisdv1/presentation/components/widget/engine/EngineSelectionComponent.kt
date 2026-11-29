package com.shifthackz.aisdv1.presentation.components.widget.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.mvi.MviComponent
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.components.widget.input.DropdownTextField
import org.koin.mp.KoinPlatform.getKoin

/**
 * Binds the shared model picker to its injected view model and renders provider-specific choices.
 *
 * @param modifier Placement of the provider’s checkpoint selector.
 *
 * @author Dmitriy Moroz
 */
@Composable
fun EngineSelectionComponent(
    modifier: Modifier = Modifier,
) {
    val koin = remember { getKoin() }
    val viewModel = remember(koin) {
        koin.get<EngineSelectionViewModel>()
    }
    MviComponent(
        viewModel = viewModel,
    ) { state, intentHandler ->
        EngineSelectionContent(
            state = state,
            modifier = modifier,
            processIntent = intentHandler,
        )
    }
}

/**
 * Displays checkpoint choices and selection/loading state for the active provider.
 *
 * @param state Provider-specific choices, selected identifier and discovery status.
 * @param processIntent Delivers model selection and refresh requests to the view model.
 * @param modifier Placement of the provider’s checkpoint selector.
 *
 * @author Dmitriy Moroz
 */
@Composable
fun EngineSelectionContent(
    state: EngineSelectionState,
    processIntent: (EngineSelectionIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.mode) {
        ServerSource.AUTOMATIC1111 -> DropdownTextField(
            label = Localization.string("hint_sd_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.selectedSdModel,
            items = state.sdModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it)) },
        )

        ServerSource.EASY_DIFFUSION -> EasyDiffusionEngineContent(state, processIntent, modifier)

        ServerSource.SWARM_UI -> DropdownTextField(
            label = Localization.string("hint_sd_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.selectedSwarmModel,
            items = state.swarmModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it)) },
        )

        ServerSource.HUGGING_FACE -> DropdownTextField(
            label = Localization.string("hint_hugging_face_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.selectedHfModel,
            items = state.hfModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it)) },
        )

        ServerSource.STABILITY_AI -> DropdownTextField(
            label = Localization.string("hint_stability_ai_engine").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.selectedStEngine,
            items = state.stEngines,
            onItemSelected = { processIntent(EngineSelectionIntent(it)) },
        )

        ServerSource.LOCAL_MICROSOFT_ONNX -> DropdownTextField(
            label = Localization.string("hint_sd_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.localAiModels.firstOrNull { it.id == state.selectedLocalAiModelId },
            items = state.localAiModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it.id)) },
            displayDelegate = { it.name.asUiText() },
        )

        ServerSource.LOCAL_STABLE_DIFFUSION_CPP -> DropdownTextField(
            label = Localization.string("hint_sd_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.localAiModels.firstOrNull { it.id == state.selectedLocalAiModelId },
            items = state.localAiModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it.id)) },
            displayDelegate = { it.name.asUiText() },
        )

        ServerSource.LOCAL_APPLE_CORE_ML -> DropdownTextField(
            label = Localization.string("hint_sd_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.localAiModels.firstOrNull { it.id == state.selectedLocalAiModelId },
            items = state.localAiModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it.id)) },
            displayDelegate = { it.name.asUiText() },
        )

        ServerSource.LOCAL_MNN,
        ServerSource.LOCAL_APPLE_BONSAI -> DropdownTextField(
            label = Localization.string("hint_sd_model").asUiText(),
            loading = state.loading,
            modifier = modifier,
            value = state.localAiModels.firstOrNull { it.id == state.selectedLocalAiModelId },
            items = state.localAiModels,
            onItemSelected = { processIntent(EngineSelectionIntent(it.id)) },
            displayDelegate = { it.name.asUiText() },
        )

        ServerSource.LOCAL_GOOGLE_MEDIA_PIPE,
        ServerSource.HORDE,
        ServerSource.OPEN_AI,
        ServerSource.OPEN_AI_COMPATIBLE,
        ServerSource.OPEN_AI_OAUTH,
        ServerSource.FAL_AI,
        ServerSource.ARLI_AI,
            -> Unit
    }
}
