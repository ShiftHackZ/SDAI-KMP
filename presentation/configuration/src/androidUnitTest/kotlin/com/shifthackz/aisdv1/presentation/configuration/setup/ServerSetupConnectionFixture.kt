package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.navigation.LaunchSource
import com.shifthackz.aisdv1.core.navigation.router.ServerSetupRouter
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.core.validation.common.CommonStringValidator
import com.shifthackz.aisdv1.core.validation.url.UrlValidator
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.LocalModelCatalogResult
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthIdentity
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.feature.openaioauth.OpenAiOAuthGateway
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.huggingface.FetchHuggingFaceModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToA1111UseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToArliAiUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToEasyDiffusionUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToFalAiUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToHordeUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToHuggingFaceUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToOpenAiCompatibleUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToOpenAiUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToStabilityAiUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToSwarmUiUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.GetConfigurationUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ResetAuthorizationCredentialsUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.RetryAuthorizationStorageUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.SetServerConfigurationUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/**
 * Connects provider setup to controlled domain boundaries and uses the production ViewModel for user intents.
 *
 * @param scope Scheduler for loading, connection, and sign-in work.
 * @param configuration Previously saved configuration loaded when Settings opens.
 * @param local Model catalog and runtime-specific connection boundaries for local setup tests.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ServerSetupConnectionFixture(
    private val scope: TestScope,
    configuration: Configuration = Configuration(),
    local: LocalServerSetupConnections? = null,
) : AutoCloseable {
    val automatic1111 = mockk<ConnectToA1111UseCase>()
    val swarm = mockk<ConnectToSwarmUiUseCase>()
    val easyDiffusion = mockk<ConnectToEasyDiffusionUseCase>()
    val horde = mockk<ConnectToHordeUseCase>()
    val huggingFace = mockk<ConnectToHuggingFaceUseCase>()
    val openAi = mockk<ConnectToOpenAiUseCase>()
    val compatible = mockk<ConnectToOpenAiCompatibleUseCase>()
    val stability = mockk<ConnectToStabilityAiUseCase>()
    val fal = mockk<ConnectToFalAiUseCase>()
    val arli = mockk<ConnectToArliAiUseCase>()
    val identities = MutableStateFlow<OpenAiOAuthIdentity?>(null)
    val oauth = mockk<OpenAiOAuthGateway> {
        every { observeIdentity() } returns identities
        coEvery { currentIdentity() } answers { identities.value }
    }
    val loadConfiguration = mockk<GetConfigurationUseCase> {
        coEvery { this@mockk.invoke() } returns configuration
    }
    val fetchHuggingFaceModels = mockk<FetchHuggingFaceModelsUseCase> {
        coEvery { this@mockk.invoke() } returns emptyList()
    }
    val retryAuthorizationStorage = mockk<RetryAuthorizationStorageUseCase>(relaxUnitFun = true)
    val resetAuthorizationCredentials =
        mockk<ResetAuthorizationCredentialsUseCase>(relaxUnitFun = true)
    val saveConfiguration = mockk<SetServerConfigurationUseCase>(relaxUnitFun = true)
    val router = mockk<ServerSetupRouter>(relaxUnitFun = true)
    val preferences = mockk<PreferenceManager>(relaxUnitFun = true)
    val errors = mutableListOf<Throwable>()
    val urlValidator = mockk<UrlValidator> {
        every { this@mockk.invoke(any()) } returns ValidationResult(isValid = true)
    }

    private val dispatcher = StandardTestDispatcher(scope.testScheduler)
    val model = ServerSetupViewModel(
        diagnostics = mockk(relaxed = true),
        launchSource = LaunchSource.SETTINGS,
        dispatchersProvider = object : DispatchersProvider {
            override val io = dispatcher
            override val ui = dispatcher
            override val immediate = dispatcher
        },
        buildInfoProvider = mockk<BuildInfoProvider> {
            every { platform } returns (local?.platform ?: Platform.ANDROID)
            every { type } returns if (local == null) BuildType.PLAY else BuildType.FULL
        },
        getCachedLocalModelCatalogUseCase = mockk {
            coEvery { this@mockk.invoke(any()) } answers {
                local?.models(firstArg<LocalAiModel.Type>()).orEmpty()
            }
        },
        refreshLocalModelCatalogUseCase = mockk {
            coEvery { this@mockk.invoke(any()) } answers {
                LocalModelCatalogResult(local?.models(firstArg<LocalAiModel.Type>()).orEmpty())
            }
        },
        getConfigurationUseCase = loadConfiguration,
        connectToMnnUseCase = local?.mnn ?: mockk(),
        fetchHuggingFaceModelsUseCase = fetchHuggingFaceModels,
        urlValidator = urlValidator,
        stringValidator = mockk<CommonStringValidator> {
            every { this@mockk.invoke(any()) } answers {
                if (firstArg<String?>().isNullOrBlank()) {
                    ValidationResult(
                        isValid = false,
                        validationError = CommonStringValidator.Error.Empty
                    )
                } else ValidationResult(isValid = true)
            }
        },
        filePathValidator = mockk(),
        connectToA1111UseCase = automatic1111,
        connectToSwarmUiUseCase = swarm,
        connectToHordeUseCase = horde,
        connectToHuggingFaceUseCase = huggingFace,
        connectToLocalDiffusionUseCase = local?.onnx ?: mockk(),
        connectToMediaPipeUseCase = local?.mediaPipe ?: mockk(),
        connectToSdxlUseCase = local?.sdCpp ?: mockk(),
        connectToCoreMlUseCase = local?.coreMl ?: mockk(),
        connectToBonsaiUseCase = local?.bonsai ?: mockk(),
        connectToOpenAiCompatibleUseCase = compatible,
        connectToEasyDiffusionUseCase = easyDiffusion,
        connectToOpenAiUseCase = openAi,
        connectToStabilityAiUseCase = stability,
        connectToFalAiUseCase = fal,
        connectToArliAiUseCase = arli,
        modelDownloadManager = mockk { every { batches } returns flowOf(emptyList()) },
        deleteModelUseCase = mockk(),
        storageUsageObserver = mockk(),
        linksProvider = mockk { every { demoModeUrl } returns "https://demo.example.test" },
        preferenceManager = preferences,
        router = router,
        openAiOAuthGateway = oauth,
        setServerConfigurationUseCase = saveConfiguration,
        retryAuthorizationStorageUseCase = retryAuthorizationStorage,
        resetAuthorizationCredentialsUseCase = resetAuthorizationCredentials,
        onError = { errors.add(it) },
    )

    /**
     * Advances from provider choice to the editable connection form.
     *
     * @param source Provider selected from the setup list.
     * @author Dmitriy Moroz
     */
    fun selectProvider(source: ServerSource) {
        scope.runCurrent()
        model.processIntent(ServerSetupIntent.UpdateServerMode(source))
        model.processIntent(ServerSetupIntent.MainButtonClick)
        scope.runCurrent()
    }

    /**
     * Submits the active connection form and runs immediate connection work.
     *
     * @author Dmitriy Moroz
     */
    fun submitConnection() {
        model.processIntent(ServerSetupIntent.MainButtonClick)
        scope.runCurrent()
    }

    override fun close() = model.onRouteDisposed()
}
