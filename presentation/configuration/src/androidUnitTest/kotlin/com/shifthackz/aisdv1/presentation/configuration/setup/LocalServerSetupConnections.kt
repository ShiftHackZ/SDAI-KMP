package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToBonsaiUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToCoreMlUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToLocalDiffusionUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToMediaPipeUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToMnnUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToSdxlUseCase
import io.mockk.coEvery
import io.mockk.mockk

/**
 * Supplies a real setup model to the selected platform and observes its runtime-specific connector.
 *
 * @param platform Platform whose local provider availability is being exercised.
 * @param catalogModel Managed model shown for the associated runtime family.
 * @author Dmitriy Moroz
 */
internal class LocalServerSetupConnections(
    val platform: Platform,
    private val catalogModel: LocalAiModel,
) {
    val mnn = mockk<ConnectToMnnUseCase> {
        coEvery { this@mockk.invoke(any(), any(), any()) } returns Result.success(Unit)
    }
    val onnx = mockk<ConnectToLocalDiffusionUseCase> {
        coEvery { this@mockk.invoke(any(), any()) } returns Result.success(Unit)
    }
    val mediaPipe = mockk<ConnectToMediaPipeUseCase> {
        coEvery { this@mockk.invoke(any(), any()) } returns Result.success(Unit)
    }
    val sdCpp = mockk<ConnectToSdxlUseCase> {
        coEvery { this@mockk.invoke(any(), any()) } returns Result.success(Unit)
    }
    val coreMl = mockk<ConnectToCoreMlUseCase> {
        coEvery { this@mockk.invoke(any(), any()) } returns Result.success(Unit)
    }
    val bonsai = mockk<ConnectToBonsaiUseCase> {
        coEvery { this@mockk.invoke(any(), any()) } returns Result.success(Unit)
    }

    /**
     * Returns the installed model from its owning provider catalog.
     *
     * @param type Model family requested by setup's catalog loader.
     * @author Dmitriy Moroz
     */
    fun models(type: LocalAiModel.Type): List<LocalAiModel> =
        listOf(catalogModel).filter { it.type == type }
}
