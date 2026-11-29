package com.shifthackz.aisdv1.presentation.generation.samplers

import com.shifthackz.aisdv1.domain.entity.EasyDiffusionProgress
import com.shifthackz.aisdv1.domain.entity.HordeProcessStatus
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
import com.shifthackz.aisdv1.domain.entity.RemoteGenerationProgress
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Supplies the production generation ViewModels with independently driven provider progress feeds.
 *
 * @author Dmitriy Moroz
 */
internal class GenerationProgressStreams {
    val easyDiffusion = MutableStateFlow(EasyDiffusionProgress())
    val remote = MutableStateFlow<List<RemoteGenerationProgress>>(emptyList())
    val horde = MutableStateFlow(HordeProcessStatus(waitTimeSeconds = 0, queuePosition = null))
    val coreMl = MutableStateFlow(LocalDiffusionStatus(current = 0, total = 0))
    val stages =
        NativeGenerationEngine.entries.associateWith { MutableStateFlow(NativeGenerationStage.PREPARING) }
    val nativeProgress = NativeGenerationEngine.entries.associateWith {
        MutableStateFlow(
            LocalDiffusionStatus(
                0,
                0
            )
        )
    }
}
