package com.shifthackz.aisdv1.presentation.generation.samplers

import kotlinx.coroutines.flow.flowOf

import com.shifthackz.aisdv1.domain.entity.MnnBackend
import com.shifthackz.aisdv1.presentation.components.widget.image.OriginalImageBudget
import androidx.lifecycle.viewModelScope
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.core.validation.seed.SeedValidator
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.benchmark.LocalGenerationGateResult
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.domain.feature.openaioauth.OpenAiOAuthGateway
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.interactor.wakelock.WakeLockInterActor
import com.shifthackz.aisdv1.domain.usecase.arliai.FetchAndGetArliAiModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.forgemodule.GetForgeModulesUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveBonsaiProcessStatusUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveCoreMlProcessStatusUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveHordeProcessStatusUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveLocalDiffusionProcessStatusUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveStableDiffusionCppProcessStatusUseCase
import com.shifthackz.aisdv1.domain.usecase.sdsampler.GetStableDiffusionSamplersUseCase
import com.shifthackz.aisdv1.domain.usecase.sdscript.IsADetailerAvailableUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.GetConfigurationUseCase
import com.shifthackz.aisdv1.domain.usecase.wakelock.AcquireWakelockUseCase
import com.shifthackz.aisdv1.domain.usecase.wakelock.ReleaseWakeLockUseCase
import com.shifthackz.aisdv1.presentation.components.core.GenerationFormUpdateEvent
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageIntent
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageViewModel
import com.shifthackz.aisdv1.presentation.generation.img2img.toImageToImageIntent
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageIntent
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageViewModel
import com.shifthackz.aisdv1.presentation.generation.txt2img.toTextToImageIntent
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationInputFormEvent
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationInputFormState
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow


/**
 * Creates either production generation view model with deterministic metadata and settings inputs.
 * Unrelated generation dependencies are strict mocks so these tests cannot accidentally generate images.
 *
 * @param type Generation screen whose actual sampler state and recovery intent are exercised.
 * @param dispatcher Dispatcher sharing the test scheduler and installed Main dispatcher.
 * @param getSamplers Configurable sampler boundary for failed, delayed, empty and successful attempts.
 * @param immediateDispatcher Entry dispatcher, optionally eager to model Main.immediate initialization.
 * @param seedValidator Seed validator supplied to both production view models; unrelated sampler tests accept all seeds.
 * @param nativeSeedValidator Validator configured for native providers, independently supplied by seed tests.
 * @param easyDiffusionSeedValidator Validator configured for the Easy Diffusion unsigned 32-bit seed range.
 * @param formUpdates Shared history-to-form channel, optionally populated before the ViewModel starts.
 * @param getArliModels Model catalog request for an active ArliAI account.
 * @param getForgeModules Module discovery request for the configured Forge endpoint.
 * @param getADetailerAvailability Detects the ADetailer extension on the active endpoint.
 * @param generationProgress Running generation and status streams controlled by progress-focused tests.
 *
 * @author Dmitriy Moroz
 */
internal class SamplerRecoveryViewModelFixture(
    type: AiGenerationResult.Type,
    dispatcher: CoroutineDispatcher,
    getSamplers: GetStableDiffusionSamplersUseCase,
    immediateDispatcher: CoroutineDispatcher = dispatcher,
    seedValidator: SeedValidator = mockk {
        every { this@mockk.invoke(any()) } returns ValidationResult(isValid = true)
    },
    nativeSeedValidator: SeedValidator = seedValidator,
    easyDiffusionSeedValidator: SeedValidator = seedValidator,
    formUpdates: GenerationFormUpdateEvent = GenerationFormUpdateEvent(),
    getArliModels: FetchAndGetArliAiModelsUseCase = mockk(),
    getForgeModules: GetForgeModulesUseCase = mockk { coEvery { this@mockk.invoke() } returns emptyList() },
    getADetailerAvailability: IsADetailerAvailableUseCase = mockk { coEvery { this@mockk.invoke() } returns false },
    generationProgress: GenerationProgressStreams? = null,
) {
    val settings = MutableStateFlow(Settings(serverUrl = "http://server-a:7860"))
    val errors = mutableListOf<Throwable>()

    /**
     * Supplies saved controls independently of the observable provider settings.
     *
     * @author Dmitriy Moroz
     */
    val preferences = mockk<PreferenceManager>(relaxed = true) {
        every { observe() } returns settings
        every { textToImageSamplingSteps } returns 20
        every { textToImageCfgScale } returns 7f
        every { imageToImageSamplingSteps } returns 20
        every { imageToImageCfgScale } returns 7f
    }
    private val dispatchers = object : DispatchersProvider {
        override val io = dispatcher
        override val ui = dispatcher
        override val immediate = immediateDispatcher
    }
    private val configuration = mockk<GetConfigurationUseCase> {
        coEvery { this@mockk.invoke() } answers {
            Configuration(source = settings.value.source, serverUrl = settings.value.serverUrl)
        }
    }
    private val hordeStatus = mockk<ObserveHordeProcessStatusUseCase> {
        every { this@mockk.invoke() } returns (generationProgress?.horde ?: emptyFlow())
    }
    private val localStatus = mockk<ObserveLocalDiffusionProcessStatusUseCase> {
        every { this@mockk.invoke() } returns emptyFlow()
    }
    private val acquireWakeLock = mockk<AcquireWakelockUseCase> {
        every { this@mockk.invoke(any()) } returns Result.success(Unit)
    }
    private val releaseWakeLock = mockk<ReleaseWakeLockUseCase> {
        every { this@mockk.invoke() } returns Result.success(Unit)
    }
    private val wakeLock = object : WakeLockInterActor {
        override val acquireWakelockUseCase = acquireWakeLock
        override val releaseWakeLockUseCase = releaseWakeLock
    }
    private val textToImage: TextToImageViewModel?
    private val imageToImage: ImageToImageViewModel?

    val state: GenerationInputFormState
        get() = textToImage?.state?.value ?: checkNotNull(imageToImage).state.value

    val modal: GenerationModal
        get() = textToImage?.state?.value?.screenModal
            ?: checkNotNull(imageToImage).state.value.screenModal

    init {
        if (type == AiGenerationResult.Type.TEXT_TO_IMAGE) {
            textToImage = TextToImageViewModel(
                mnnBackendPolicy = mockk {
                    every { supportedBackends } returns listOf(
                        MnnBackend.CPU,
                        MnnBackend.OPENCL
                    )
                },
                observeMnnProcessStatusUseCase = mockk { every { this@mockk.invoke() } returns emptyFlow() },
                remoteGenerationProgressGateway = mockk {
                    every { observe() } returns (generationProgress?.remote ?: flowOf(emptyList()))
                },
                observeEasyDiffusionProgressUseCase = mockk {
                    every { this@mockk.invoke() } returns (generationProgress?.easyDiffusion
                        ?: emptyFlow())
                },
                nativeGenerationGateway = mockk {
                    every { observeStage(any()) } answers {
                        generationProgress?.stages?.get(firstArg()) ?: emptyFlow()
                    }
                    every { observeStatus(any()) } answers {
                        generationProgress?.nativeProgress?.get(
                            firstArg()
                        ) ?: emptyFlow()
                    }
                },
                diagnostics = mockk(relaxed = true),
                dispatchersProvider = dispatchers,
                getConfigurationUseCase = configuration,
                getStableDiffusionSamplersUseCase = getSamplers,
                getForgeModulesUseCase = getForgeModules,
                fetchAndGetArliAiModelsUseCase = getArliModels,
                isADetailerAvailableUseCase = getADetailerAvailability,
                textToImageUseCase = mockk {
                    if (generationProgress != null) coEvery { this@mockk.invoke(any()) } coAnswers { awaitCancellation() }
                },
                saveGenerationResultUseCase = mockk(),
                saveLastResultToCacheUseCase = mockk(),
                interruptSourceGenerationUseCase = mockk(relaxUnitFun = true),
                observeHordeProcessStatusUseCase = hordeStatus,
                observeLocalDiffusionProcessStatusUseCase = localStatus,
                observeStableDiffusionCppProcessStatusUseCase = mockk<ObserveStableDiffusionCppProcessStatusUseCase> {
                    every { this@mockk.invoke() } returns emptyFlow()
                },
                observeCoreMlProcessStatusUseCase = mockk<ObserveCoreMlProcessStatusUseCase> {
                    every { this@mockk.invoke() } returns (generationProgress?.coreMl
                        ?: emptyFlow())
                },
                observeBonsaiProcessStatusUseCase = mockk<ObserveBonsaiProcessStatusUseCase> {
                    every { this@mockk.invoke() } returns emptyFlow()
                },
                preferenceManager = preferences,
                backgroundTaskManager = mockk(),
                backgroundWorkObserver = mockk { every { hasActiveTasks() } returns false },
                wakeLockInterActor = wakeLock,
                platformServices = mockk { every { supportsBackgroundGeneration } returns false },
                buildInfoProvider = BuildInfoProvider.stub,
                generationFormUpdateEvent = formUpdates,
                dimensionValidator = mockk {
                    every { this@mockk.invoke(any()) } returns ValidationResult(
                        isValid = true
                    )
                },
                seedValidator = seedValidator,
                nativeSeedValidator = nativeSeedValidator,
                mnnSeedValidator = nativeSeedValidator,
                easyDiffusionSeedValidator = easyDiffusionSeedValidator,
                evaluateGenerationBenchmarkUseCase = { mockk { coEvery { this@mockk.invoke(any()) } returns LocalGenerationGateResult.Ready } },
                recordBenchmarkPromptAnswerUseCase = { mockk() },
                suppressBenchmarkWarningsUseCase = { mockk() },
                imageSaver = mockk(),
                imageSharer = mockk(),
                router = mockk(),
                openAiOAuthGateway = mockk<OpenAiOAuthGateway> {
                    every { observeIdentity() } returns emptyFlow()
                    coEvery { currentIdentity() } returns null
                },
                providerSelectionGuard = mockk(),
                onError = errors::add,
            )
            imageToImage = null
        } else {
            textToImage = null
            imageToImage = ImageToImageViewModel(
                remoteGenerationProgressGateway = mockk {
                    every { observe() } returns (generationProgress?.remote ?: flowOf(emptyList()))
                },
                observeEasyDiffusionProgressUseCase = mockk {
                    every { this@mockk.invoke() } returns (generationProgress?.easyDiffusion
                        ?: emptyFlow())
                },
                originalImageBudget = OriginalImageBudget(32 * 1024 * 1024, 16_777_216L),
                diagnostics = mockk(relaxed = true),
                dispatchersProvider = dispatchers,
                getConfigurationUseCase = configuration,
                getStableDiffusionSamplersUseCase = getSamplers,
                getForgeModulesUseCase = getForgeModules,
                fetchAndGetArliAiModelsUseCase = getArliModels,
                isADetailerAvailableUseCase = getADetailerAvailability,
                getRandomImageUseCase = mockk(),
                imageToImageUseCase = mockk {
                    if (generationProgress != null) coEvery { this@mockk.invoke(any()) } coAnswers { awaitCancellation() }
                },
                saveGenerationResultUseCase = mockk(),
                saveLastResultToCacheUseCase = mockk(),
                interruptSourceGenerationUseCase = mockk(relaxUnitFun = true),
                observeHordeProcessStatusUseCase = hordeStatus,
                observeCoreMlProcessStatusUseCase = mockk<ObserveCoreMlProcessStatusUseCase> {
                    every { this@mockk.invoke() } returns (generationProgress?.coreMl
                        ?: emptyFlow())
                },
                observeLocalDiffusionProcessStatusUseCase = localStatus,
                preferenceManager = preferences,
                backgroundTaskManager = mockk(),
                backgroundWorkObserver = mockk { every { hasActiveTasks() } returns false },
                wakeLockInterActor = wakeLock,
                platformServices = mockk { every { supportsBackgroundGeneration } returns false },
                buildInfoProvider = BuildInfoProvider.stub,
                generationFormUpdateEvent = formUpdates,
                dimensionValidator = mockk {
                    every { this@mockk.invoke(any()) } returns ValidationResult(
                        isValid = true
                    )
                },
                seedValidator = seedValidator,
                nativeSeedValidator = nativeSeedValidator,
                easyDiffusionSeedValidator = easyDiffusionSeedValidator,
                evaluateGenerationBenchmarkUseCase = { mockk { coEvery { this@mockk.invoke(any()) } returns LocalGenerationGateResult.Ready } },
                recordBenchmarkPromptAnswerUseCase = { mockk() },
                suppressBenchmarkWarningsUseCase = { mockk() },
                imageSaver = mockk(),
                imageSharer = mockk(),
                router = mockk(),
                platformActions = mockk(),
                onError = errors::add,
            )
        }
    }

    /**
     * Sends an input edit through the selected screen's production event mapping and view model.
     *
     * @param event edit emitted by the shared generation form.
     *
     * @author Dmitriy Moroz
     */
    fun process(event: GenerationInputFormEvent) {
        textToImage?.processIntent(checkNotNull(event.toTextToImageIntent()))
        imageToImage?.processIntent(checkNotNull(event.toImageToImageIntent()))
    }

    /**
     * Sends the recovery intent used by the inline Retry action and foreground lifecycle callback.
     *
     * @author Dmitriy Moroz
     */
    fun retry() {
        textToImage?.processIntent(TextToImageIntent.RetrySamplers)
        imageToImage?.processIntent(ImageToImageIntent.RetrySamplers)
    }

    /**
     * Submits the current form through the same confirmation intent as the screen.
     *
     * @param inputBase64 Source image supplied when the active form edits an image.
     * @author Dmitriy Moroz
     */
    fun generate(inputBase64: String) {
        textToImage?.processIntent(TextToImageIntent.Generate)
        imageToImage?.let {
            it.processIntent(ImageToImageIntent.ApplyImageInput(inputBase64))
            it.processIntent(ImageToImageIntent.Generate)
        }
    }

    /**
     * Requests cancellation through the active screen's generation controls.
     *
     * @author Dmitriy Moroz
     */
    fun cancel() {
        textToImage?.processIntent(TextToImageIntent.CancelGeneration)
        imageToImage?.processIntent(ImageToImageIntent.CancelGeneration)
    }

    /**
     * Cancels the production view-model scope, including its settings and identity observers.
     *
     * @author Dmitriy Moroz
     */
    fun close() {
        textToImage?.viewModelScope?.cancel()
        imageToImage?.viewModelScope?.cancel()
    }
}
