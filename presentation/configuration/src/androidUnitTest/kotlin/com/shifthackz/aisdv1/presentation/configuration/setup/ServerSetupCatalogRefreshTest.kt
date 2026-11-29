package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.navigation.LaunchSource
import com.shifthackz.aisdv1.core.navigation.router.ServerSetupRouter
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.LocalModelCatalogResult
import com.shifthackz.aisdv1.domain.entity.MnnBackend
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleConnection
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.feature.auth.AuthorizationCredentials
import com.shifthackz.aisdv1.domain.feature.openaioauth.OpenAiOAuthGateway
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetCachedLocalModelCatalogUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.DeleteModelUseCase
import com.shifthackz.aisdv1.domain.entity.DownloadState
import com.shifthackz.aisdv1.presentation.components.service.storage.StorageUsageObserver
import com.shifthackz.aisdv1.domain.usecase.downloadable.RefreshLocalModelCatalogUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToMnnUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ConnectToOpenAiCompatibleUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.GetConfigurationUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ResetAuthorizationCredentialsUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.RetryAuthorizationStorageUseCase
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnAndroid
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnPlatform
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.shifthackz.aisdv1.domain.entity.ModelDownloadBatch
import com.shifthackz.aisdv1.domain.entity.ModelDownloadRequest
import com.shifthackz.aisdv1.domain.feature.work.ModelDownloadManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Exercises catalog work, credential recovery, and connection completion through setup intents.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerSetupCatalogRefreshTest {
    private val getCachedLocalModelCatalogUseCase = mockk<GetCachedLocalModelCatalogUseCase>()
    private val batches = MutableStateFlow<List<ModelDownloadBatch>>(emptyList())
    private val modelDownloadManager = mockk<ModelDownloadManager>(relaxed = true)
    private val errors = mutableListOf<Throwable>()
    private val deleteModelUseCase = mockk<DeleteModelUseCase>()
    private val refreshLocalModelCatalogUseCase = mockk<RefreshLocalModelCatalogUseCase>()
    private val getConfigurationUseCase = mockk<GetConfigurationUseCase>()
    private val connectToMnnUseCase = mockk<ConnectToMnnUseCase>()
    private val connectToOpenAiCompatibleUseCase = mockk<ConnectToOpenAiCompatibleUseCase>()
    private val retryAuthorizationStorage = mockk<RetryAuthorizationStorageUseCase>()
    private val resetAuthorizationCredentials = mockk<ResetAuthorizationCredentialsUseCase>()
    private val router = mockk<ServerSetupRouter>(relaxUnitFun = true)
    private val preferenceManager = mockk<PreferenceManager>(relaxed = true)
    private val storageUsageObserver = mockk<StorageUsageObserver>(relaxed = true)
    private val openAiOAuthGateway = mockk<OpenAiOAuthGateway>()
    private val buildInfoProvider = mockk<BuildInfoProvider> {
        every { type } returns BuildType.FULL
        every { platform } returns Platform.ANDROID
    }
    private var viewModel: ServerSetupViewModel? = null

    @Before
    fun initialize() {
        mockkStatic(::isServerSourceAvailableOnPlatform)
        every { isServerSourceAvailableOnPlatform(any()) } answers {
            isServerSourceAvailableOnAndroid(firstArg(), arrayOf("arm64-v8a"))
        }
        coEvery { getConfigurationUseCase() } returns Configuration(
            source = ServerSource.LOCAL_MNN,
            localMnnModelId = LocalAiModel.CustomMnn.id,
            localMnnModelPath = "/custom/bundle",
        )
        batches.value = emptyList()
        every { modelDownloadManager.batches } returns batches
        coEvery { modelDownloadManager.start(any(), any()) } coAnswers {
            val request = firstArg<ModelDownloadRequest>()
            val shouldReplace = secondArg<Boolean>()
            batches.value =
                batches.value.filterNot { shouldReplace || it.type == request.type && it.modelId == request.modelId } + listOf(
                    ModelDownloadBatch(
                        request.type,
                        request.modelId,
                        DownloadState.Downloading(50),
                        isBatch = request.isBatch,
                        workId = request.modelId.orEmpty(),
                    )
                )
        }
        coEvery { modelDownloadManager.cancel(any(), any()) } coAnswers {
            val type = firstArg<LocalAiModel.Type?>()
            val id = secondArg<String?>()
            batches.value = batches.value.map {
                if ((type == null || it.type == type) && (id == null || it.modelId == id)) it.copy(
                    progress = DownloadState.Unknown,
                    isRunning = false
                ) else it
            }
        }
        every { openAiOAuthGateway.observeIdentity() } returns flowOf(null)
        coEvery { openAiOAuthGateway.currentIdentity() } returns null
        coEvery { getCachedLocalModelCatalogUseCase(any()) } returns emptyList()
        coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns listOf(
            LocalAiModel.CustomMnn
        )
        coEvery { deleteModelUseCase(any()) } returns Unit
        coEvery { refreshLocalModelCatalogUseCase(any()) } returns LocalModelCatalogResult(emptyList())
        coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
            listOf(LocalAiModel.CustomMnn)
        )
        coEvery { connectToMnnUseCase(any(), any(), any()) } returns Result.success(Unit)
    }

    @After
    fun dispose() {
        viewModel?.onRouteDisposed()
        unmockkStatic(::isServerSourceAvailableOnPlatform)
    }

    @Test
    fun `given catalog retry, user switches provider during coalesced refresh, expected pending inputs preserved`() =
        runTest {
            // Given
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.ONNX) } returns LocalModelCatalogResult(
                emptyList(),
                IllegalStateException("offline")
            )
            val model = createViewModel()
            advanceUntilIdle()
            assertEquals(
                LocalCatalogStatus.ERROR,
                model.state.value.localCatalogStatuses[LocalAiModel.Type.ONNX]
            )
            assertEquals(
                LocalCatalogStatus.READY,
                model.state.value.localCatalogStatuses[LocalAiModel.Type.Mnn]
            )
            val pending = CompletableDeferred<LocalModelCatalogResult>()
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } coAnswers { pending.await() }
            // When
            repeat(2) { model.processIntent(ServerSetupIntent.RetryLocalCatalog(ServerSource.LOCAL_MNN)) }
            runCurrent()
            model.processIntent(ServerSetupIntent.UpdateServerMode(ServerSource.LOCAL_MICROSOFT_ONNX))
            model.processIntent(ServerSetupIntent.AllowLocalCustomModel(true))
            model.processIntent(ServerSetupIntent.SelectLocalModelPath("/pending/onnx"))
            pending.complete(LocalModelCatalogResult(listOf(LocalAiModel.CustomMnn)))
            advanceUntilIdle()
            // Then
            coVerify(exactly = 2) { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) }
            assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, model.state.value.mode)
            assertEquals("/pending/onnx", model.state.value.localOnnxCustomModelPath)
            assertEquals(true, model.state.value.isLocalMnnCustomModel)
            assertEquals(true, model.state.value.localMnnModels.single().selected)
        }

    @Test
    fun `given MNN setup connection, persisted backend is OpenCL, expected current backend retained`() =
        runTest {
            // Given
            val model = createViewModel()
            advanceUntilIdle()
            every { preferenceManager.localMnnBackend } returns MnnBackend.OPENCL
            // When
            model.processIntent(ServerSetupIntent.ConnectToLocalHost)
            advanceUntilIdle()
            // Then
            coVerify(exactly = 1) {
                connectToMnnUseCase(
                    LocalAiModel.CustomMnn.id,
                    "/custom/bundle",
                    MnnBackend.OPENCL
                )
            }
        }

    @Test
    fun `given catalog refresh, setup is disposed before completion, expected no late state publication`() =
        runTest {
            // Given
            val model = createViewModel()
            advanceUntilIdle()
            val pending = CompletableDeferred<LocalModelCatalogResult>()
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } coAnswers { pending.await() }
            model.processIntent(ServerSetupIntent.RetryLocalCatalog(ServerSource.LOCAL_MNN))
            runCurrent()
            val previous = model.state.value
            // When
            model.onRouteDisposed()
            pending.complete(LocalModelCatalogResult(emptyList()))
            advanceUntilIdle()
            // Then
            assertEquals(previous, model.state.value)
        }

    @Test
    fun `given setup initialization, remote catalog remains pending, expected cached downloaded choices visible`() =
        runTest {
            // Given
            val downloaded = LocalAiModel.CustomMnn.copy(id = "owned-mnn", downloaded = true)
            coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns listOf(
                LocalAiModel.CustomMnn,
                downloaded
            )
            val pending = CompletableDeferred<LocalModelCatalogResult>()
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } coAnswers { pending.await() }
            // When
            val model = createViewModel()
            advanceUntilIdle()
            // Then
            assertEquals(
                true,
                model.state.value.localMnnModels.first { it.id == downloaded.id }.downloaded
            )
            assertEquals(
                LocalCatalogStatus.LOADING,
                model.state.value.localCatalogStatuses[LocalAiModel.Type.Mnn]
            )
        }

    @Test
    fun `given model download, provider and selection change before completion, expected owning list and late cancel preserved`() =
        runTest {
            // Given
            val catalog = LocalAiModel.CustomMnn.copy(
                id = "mnn-download",
                sources = listOf("https://example.com/model.zip")
            )
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(LocalAiModel.CustomMnn, catalog)
            )
            val model = createViewModel()
            advanceUntilIdle()
            // When
            model.processIntent(ServerSetupIntent.SelectLocalModel(model.state.value.localMnnModels.first { it.id == catalog.id }))
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    catalog.id,
                    catalog.sources.single(),
                    LocalAiModel.Type.Mnn
                )
            )
            runCurrent()
            val oldProgressRow = model.state.value.localMnnModels.first { it.id == catalog.id }
            model.processIntent(ServerSetupIntent.AllowLocalCustomModel(true))
            model.processIntent(ServerSetupIntent.UpdateServerMode(ServerSource.LOCAL_MICROSOFT_ONNX))
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(LocalAiModel.CustomMnn, catalog.copy(downloaded = true))
            )
            coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns listOf(
                LocalAiModel.CustomMnn, catalog.copy(downloaded = true)
            )
            batches.value = batches.value.map {
                it.copy(
                    progress = DownloadState.Complete("/owned/mnn"),
                    completedIds = listOf(catalog.id),
                    isRunning = false,
                )
            }
            advanceUntilIdle()
            // Then
            val result = model.state.value.localMnnModels.first { it.id == catalog.id }
            assertEquals(true, result.downloaded)
            assertEquals(false, result.selected)
            assertEquals(
                true,
                model.state.value.localMnnModels.first { it.id == LocalAiModel.CustomMnn.id }.selected
            )
            assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, model.state.value.mode)
            model.processIntent(ServerSetupIntent.UpdateServerMode(ServerSource.LOCAL_MNN))
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(oldProgressRow))
            advanceUntilIdle()
            coVerify(exactly = 0) { deleteModelUseCase(any()) }
            assertEquals(
                true,
                model.state.value.localMnnModels.first { it.id == catalog.id }.downloaded
            )
        }

    @Test
    fun `given single model worker, cancellation starts before provider switches, expected cancellation stays with owning catalog`() =
        runTest {
            // Given
            val catalog = LocalAiModel.CustomMnn.copy(
                id = "mnn-partial",
                sources = listOf("https://example.com/model.zip")
            )
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(catalog)
            )
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    catalog.id,
                    catalog.sources.single(),
                    LocalAiModel.Type.Mnn
                )
            )
            runCurrent()
            val row = model.state.value.localMnnModels.single()
            coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns listOf(
                catalog
            )

            // When
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(row))
            model.processIntent(ServerSetupIntent.UpdateServerMode(ServerSource.LOCAL_MICROSOFT_ONNX))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { modelDownloadManager.cancel(LocalAiModel.Type.Mnn, catalog.id) }
            coVerify(exactly = 0) { deleteModelUseCase(catalog.id) }
            assertEquals(false, model.state.value.localMnnModels.single().downloaded)
            assertEquals(
                DownloadState.Unknown,
                model.state.value.localMnnModels.single().downloadState
            )
            assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, model.state.value.mode)
            verify(exactly = 1) { storageUsageObserver.notifyChanged() }
        }

    @Test
    fun `given single model worker cancellation, activation already finished, expected recovered install and storage notification`() =
        runTest {
            // Given
            val catalog = LocalAiModel.CustomMnn.copy(
                id = "mnn-installed",
                sources = listOf("https://example.com/model.zip")
            )
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(catalog)
            )
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    catalog.id,
                    catalog.sources.single(),
                    LocalAiModel.Type.Mnn
                )
            )
            runCurrent()
            val row = model.state.value.localMnnModels.single()
            coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns listOf(
                catalog.copy(downloaded = true)
            )
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(catalog.copy(downloaded = true))
            )

            // When
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(row))
            advanceUntilIdle()

            // Then
            assertEquals(true, model.state.value.localMnnModels.single().downloaded)
            assertEquals(
                emptySet<String>(),
                model.state.value.localCatalogActiveDownloads[LocalAiModel.Type.Mnn]
            )
            coVerify(exactly = 0) { deleteModelUseCase(catalog.id) }
            verify(exactly = 1) { storageUsageObserver.notifyChanged() }
        }

    @Test
    fun `given download all action, no provider work is active, expected current provider batch scheduled`() =
        runTest {
            // Given
            val model = createViewModel()
            advanceUntilIdle()
            // When
            model.processIntent(ServerSetupIntent.DownloadAllModels)
            advanceUntilIdle()
            // Then
            coVerify(exactly = 1) {
                modelDownloadManager.start(
                    ModelDownloadRequest(LocalAiModel.Type.Mnn),
                    false
                )
            }
        }

    @Test
    fun `given other provider download, download all is clicked then dialog closed, expected existing worker unchanged`() =
        runTest {
            // Given
            val work = ModelDownloadBatch(
                LocalAiModel.Type.ONNX,
                "first",
                DownloadState.Downloading(30),
                isBatch = false,
                workId = "other"
            )
            batches.value = listOf(work)
            val model = createViewModel()
            advanceUntilIdle()
            // When
            model.processIntent(ServerSetupIntent.DownloadAllModels)
            val dialog = model.state.value.modal
            model.processIntent(ServerSetupIntent.DismissDialog)
            advanceUntilIdle()
            // Then
            assertEquals(ServerSetupState.Modal.SwitchModelDownloads(LocalAiModel.Type.Mnn), dialog)
            assertEquals(ServerSetupState.Modal.None, model.state.value.modal)
            assertEquals(listOf(work), batches.value)
            coVerify(exactly = 0) { modelDownloadManager.start(any(), any()) }
            coVerify(exactly = 0) { modelDownloadManager.cancel(any(), any()) }
        }

    @Test
    fun `given other provider download, switch is confirmed, expected captured destination replaces existing work`() =
        runTest {
            // Given
            batches.value = listOf(ModelDownloadBatch(LocalAiModel.Type.ONNX, workId = "other"))
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(ServerSetupIntent.DownloadAllModels)
            // When
            model.processIntent(ServerSetupIntent.ConfirmModelDownloadSwitch)
            advanceUntilIdle()
            // Then
            coVerify(exactly = 1) {
                modelDownloadManager.start(
                    ModelDownloadRequest(LocalAiModel.Type.Mnn),
                    true
                )
            }
            assertEquals(ServerSetupState.Modal.None, model.state.value.modal)
        }

    @Test
    fun `given current provider single download, download all intent arrives, expected active transfer retained`() =
        runTest {
            // Given
            batches.value = listOf(
                ModelDownloadBatch(
                    LocalAiModel.Type.Mnn,
                    "first",
                    isBatch = false,
                    workId = "single"
                )
            )
            val model = createViewModel()
            advanceUntilIdle()
            // When
            model.processIntent(ServerSetupIntent.DownloadAllModels)
            advanceUntilIdle()
            // Then
            coVerify(exactly = 0) { modelDownloadManager.start(any(), any()) }
            coVerify(exactly = 0) { modelDownloadManager.cancel(any(), any()) }
        }

    @Test
    fun `given concurrent single model downloads, one row is cancelled, expected other row continues without network catalog reload`() =
        runTest {
            // Given
            val first = LocalAiModel(
                "first",
                LocalAiModel.Type.Mnn,
                "First",
                "1 GB",
                listOf("https://models/first")
            )
            val second = first.copy(id = "second", sources = listOf("https://models/second"))
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(first, second)
            )
            coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns listOf(
                first,
                second
            )
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    first.id,
                    first.sources.single(),
                    first.type
                )
            )
            runCurrent()
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    second.id,
                    second.sources.single(),
                    second.type
                )
            )
            runCurrent()
            val row = model.state.value.localMnnModels.first { it.id == first.id }
            // When
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(row))
            advanceUntilIdle()
            // Then
            coVerify(exactly = 1) { modelDownloadManager.cancel(first.type, first.id) }
            coVerify(exactly = 1) { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) }
            assertEquals(
                DownloadState.Unknown,
                model.state.value.localMnnModels.first { it.id == first.id }.downloadState
            )
            assertEquals(
                DownloadState.Downloading(50),
                model.state.value.localMnnModels.first { it.id == second.id }.downloadState
            )
            assertEquals(
                LocalCatalogStatus.READY,
                model.state.value.localCatalogStatuses[first.type]
            )
            assertEquals(emptySet<LocalAiModel.Type>(), model.state.value.refreshingLocalCatalogs)
        }

    @Test
    fun `given failed catalog, retry remains pending, expected error card status retained with refreshing flag`() =
        runTest {
            // Given
            val failure = IllegalStateException("offline")
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
                listOf(LocalAiModel.CustomMnn),
                failure
            )
            val model = createViewModel()
            advanceUntilIdle()
            val pending = CompletableDeferred<LocalModelCatalogResult>()
            coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } coAnswers { pending.await() }
            // When
            model.processIntent(ServerSetupIntent.RetryLocalCatalog(ServerSource.LOCAL_MNN))
            runCurrent()
            val during = model.state.value
            pending.complete(LocalModelCatalogResult(listOf(LocalAiModel.CustomMnn), failure))
            advanceUntilIdle()
            // Then
            assertEquals(
                LocalCatalogStatus.ERROR,
                during.localCatalogStatuses[LocalAiModel.Type.Mnn]
            )
            assertEquals(setOf(LocalAiModel.Type.Mnn), during.refreshingLocalCatalogs)
            assertEquals(
                LocalCatalogStatus.ERROR,
                model.state.value.localCatalogStatuses[LocalAiModel.Type.Mnn]
            )
            assertEquals(emptySet<LocalAiModel.Type>(), model.state.value.refreshingLocalCatalogs)
        }

    @Test
    fun `given persisted terminal failure, setup opens after work ended, expected no historical error dialog replay`() =
        runTest {
            // Given
            batches.value = listOf(
                ModelDownloadBatch(
                    LocalAiModel.Type.Mnn,
                    progress = DownloadState.Error(IllegalStateException("old failure")),
                    isRunning = false,
                    workId = "history"
                )
            )
            // When
            val model = createViewModel()
            advanceUntilIdle()
            // Then
            assertEquals(ServerSetupState.Modal.None, model.state.value.modal)
            verify(exactly = 0) { storageUsageObserver.notifyChanged() }
        }

    @Test
    fun `given unavailable authorization storage and a pending endpoint edit, retry is pressed twice, expected one recovery with the draft intact`() =
        runTest {
            // Given
            val original = Configuration(
                source = ServerSource.AUTOMATIC1111,
                serverUrl = "https://saved.example.com",
                authorizationStorageFailure = AuthorizationStorageFailure.Reason.UNAVAILABLE,
            )
            coEvery { getConfigurationUseCase() } returns original
            val pending = CompletableDeferred<Unit>()
            coEvery { retryAuthorizationStorage() } coAnswers { pending.await() }
            val model = createViewModel()
            advanceUntilIdle()
            val draftUrl = "https://edited.example.com"
            model.processIntent(ServerSetupIntent.UpdateServerUrl(draftUrl))
            val restored = AuthorizationCredentials.HttpBasic("test-user", "test-password")

            // When
            model.processIntent(ServerSetupIntent.RetryAuthorizationStorage)
            model.processIntent(ServerSetupIntent.RetryAuthorizationStorage)
            runCurrent()
            assertTrue(model.state.value.isAuthorizationStorageBusy)
            coEvery { getConfigurationUseCase() } returns original.copy(
                authorizationStorageFailure = null,
                authCredentials = restored,
            )
            pending.complete(Unit)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { retryAuthorizationStorage() }
            assertFalse(model.state.value.isAuthorizationStorageBusy)
            assertNull(model.state.value.authorizationStorageFailure)
            assertEquals(draftUrl, model.state.value.serverUrl)
            assertEquals(restored, model.state.value.credentialsDomain())
        }

    @Test
    fun `given unreadable authorization storage, reset is cancelled and then explicitly confirmed, expected one reset and any failure remains visible`() =
        runTest {
            // Given
            val originalReason = AuthorizationStorageFailure.Reason.UNREADABLE
            val resetFailure = AuthorizationStorageFailure.Reason.PERSISTENCE
            coEvery { getConfigurationUseCase() } returns Configuration(
                source = ServerSource.AUTOMATIC1111,
                authorizationStorageFailure = originalReason,
            )
            coEvery { resetAuthorizationCredentials() } throws AuthorizationStorageFailure(
                resetFailure
            )
            val model = createViewModel()
            advanceUntilIdle()

            // When
            model.processIntent(ServerSetupIntent.RequestAuthorizationReset)
            model.processIntent(ServerSetupIntent.CancelAuthorizationReset)
            model.processIntent(ServerSetupIntent.ConfirmAuthorizationReset)
            runCurrent()
            coVerify(exactly = 0) { resetAuthorizationCredentials() }
            model.processIntent(ServerSetupIntent.RequestAuthorizationReset)
            model.processIntent(ServerSetupIntent.ConfirmAuthorizationReset)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { resetAuthorizationCredentials() }
            assertEquals(resetFailure, model.state.value.authorizationStorageFailure)
            assertFalse(model.state.value.isAuthorizationResetConfirmationVisible)
            assertFalse(model.state.value.isAuthorizationStorageBusy)
        }

    @Test
    fun `given compatible endpoint with unavailable model discovery, setup is acknowledged, expected one connection and navigation after confirmation`() =
        runTest {
            // Given
            val endpoint = "https://models.example.com/api/v1"
            coEvery { getConfigurationUseCase() } returns Configuration(
                source = ServerSource.OPEN_AI_COMPATIBLE,
                openAiCompatibleUrl = endpoint,
            )
            coEvery { connectToOpenAiCompatibleUseCase(endpoint, "") } returns Result.success(
                OpenAiCompatibleConnection.UNVERIFIED
            )
            val model = createViewModel()
            advanceUntilIdle()

            // When
            model.processIntent(ServerSetupIntent.MainButtonClick)
            model.processIntent(ServerSetupIntent.MainButtonClick)
            advanceUntilIdle()
            assertEquals(ServerSetupState.Modal.ConnectionUnverified, model.state.value.modal)
            verify(exactly = 0) { router.navigateToPostSetupConfigLoader() }
            model.processIntent(ServerSetupIntent.AcknowledgeUnverifiedConnection)

            // Then
            coVerify(exactly = 1) { connectToOpenAiCompatibleUseCase(endpoint, "") }
            verify(exactly = 1) { router.navigateToPostSetupConfigLoader() }
            assertEquals(ServerSetupState.Modal.None, model.state.value.modal)
        }

    @Test
    fun `given a catalog model is available but absent, its action button is pressed, expected source selection without scheduling`() =
        runTest {
            // Given
            val catalogModel = catalogFixture(downloaded = false)
            val model = createViewModel()
            advanceUntilIdle()
            val row = model.state.value.localMnnModels.single { it.id == catalogModel.id }

            // When
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(row))
            advanceUntilIdle()

            // Then
            assertEquals(
                ServerSetupState.Modal.SelectDownloadSource(catalogModel.id, LocalAiModel.Type.Mnn),
                model.state.value.modal,
            )
            coVerify(exactly = 0) { modelDownloadManager.start(any(), any()) }
        }

    @Test
    fun `given download source is chosen for a catalog model, scheduling throws, expected error dialog and no active row`() =
        runTest {
            // Given
            val catalogModel = catalogFixture(downloaded = false)
            val model = createViewModel()
            advanceUntilIdle()
            val row = model.state.value.localMnnModels.single { it.id == catalogModel.id }
            val failure = IllegalStateException("Work could not be queued")
            coEvery { modelDownloadManager.start(any(), false) } throws failure
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(row))

            // When
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    row.id,
                    catalogModel.sources.single(),
                    LocalAiModel.Type.Mnn
                )
            )
            advanceUntilIdle()

            // Then
            assertEquals(
                ServerSetupState.Modal.Error(checkNotNull(failure.message)),
                model.state.value.modal
            )
            assertEquals(listOf<Throwable>(failure), errors)
            assertTrue(model.state.value.modelDownloadBatches.isEmpty())
        }

    @Test
    fun `given a catalog model download is already active, another source confirmation arrives, expected existing transfer retained`() =
        runTest {
            // Given
            val catalogModel = catalogFixture(downloaded = false)
            val running = ModelDownloadBatch(
                LocalAiModel.Type.Mnn,
                catalogModel.id,
                DownloadState.Downloading(32),
                isBatch = false
            )
            batches.value = listOf(running)
            val model = createViewModel()
            advanceUntilIdle()

            // When
            model.processIntent(
                ServerSetupIntent.LocalModel.DownloadConfirm(
                    catalogModel.id,
                    catalogModel.sources.single(),
                    LocalAiModel.Type.Mnn
                )
            )
            advanceUntilIdle()

            // Then
            assertEquals(listOf(running), model.state.value.modelDownloadBatches)
            coVerify(exactly = 0) { modelDownloadManager.start(any(), any()) }
        }

    @Test
    fun `given an installed MNN catalog model is confirmed for removal after a provider change, deletion finishes, expected only captured catalog updated`() =
        runTest {
            // Given
            val catalogModel = catalogFixture(downloaded = true)
            val model = createViewModel()
            advanceUntilIdle()
            val row = model.state.value.localMnnModels.single { it.id == catalogModel.id }
            model.processIntent(ServerSetupIntent.LocalModel.ClickReduce(row))
            assertEquals(
                ServerSetupState.Modal.DeleteLocalModelConfirm(row, LocalAiModel.Type.Mnn),
                model.state.value.modal
            )
            model.processIntent(ServerSetupIntent.UpdateServerMode(ServerSource.LOCAL_MICROSOFT_ONNX))

            // When
            model.processIntent(
                ServerSetupIntent.LocalModel.DeleteConfirm(
                    row,
                    LocalAiModel.Type.Mnn
                )
            )
            advanceUntilIdle()

            // Then
            assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, model.state.value.mode)
            assertEquals(ServerSetupState.Modal.None, model.state.value.modal)
            assertFalse(model.state.value.localMnnModels.single { it.id == catalogModel.id }.downloaded)
            coVerify(exactly = 1) { deleteModelUseCase(catalogModel.id) }
            verify(exactly = 1) { storageUsageObserver.notifyChanged() }
        }

    @Test
    fun `given deletion fails for a downloaded catalog model, the operation completes, expected model and storage summary left intact`() =
        runTest {
            // Given
            val catalogModel = catalogFixture(downloaded = true)
            val model = createViewModel()
            advanceUntilIdle()
            val row = model.state.value.localMnnModels.single { it.id == catalogModel.id }
            val failure = IllegalStateException("Model still in use")
            coEvery { deleteModelUseCase(row.id) } throws failure

            // When
            model.processIntent(
                ServerSetupIntent.LocalModel.DeleteConfirm(
                    row,
                    LocalAiModel.Type.Mnn
                )
            )
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.localMnnModels.single { it.id == catalogModel.id }.downloaded)
            assertEquals(listOf<Throwable>(failure), errors)
            verify(exactly = 0) { storageUsageObserver.notifyChanged() }
        }

    @Test
    fun `given another provider owns active downloads, the replacement is confirmed but cannot start, expected existing batch and failure shown`() =
        runTest {
            // Given
            val running = ModelDownloadBatch(LocalAiModel.Type.ONNX, workId = "running")
            batches.value = listOf(running)
            val model = createViewModel()
            advanceUntilIdle()
            val failure = IllegalStateException("Could not replace existing downloads")
            coEvery {
                modelDownloadManager.start(
                    ModelDownloadRequest(LocalAiModel.Type.Mnn),
                    true
                )
            } throws failure
            model.processIntent(ServerSetupIntent.DownloadAllModels)

            // When
            model.processIntent(ServerSetupIntent.ConfirmModelDownloadSwitch)
            advanceUntilIdle()

            // Then
            assertEquals(listOf(running), model.state.value.modelDownloadBatches)
            assertEquals(
                ServerSetupState.Modal.Error(checkNotNull(failure.message)),
                model.state.value.modal
            )
            assertEquals(listOf<Throwable>(failure), errors)
        }

    @Test
    fun `given an active model worker owned by this setup fails, terminal state arrives, expected dialog and storage invalidation`() =
        runTest {
            // Given
            val catalogModel = catalogFixture(downloaded = false)
            val running = ModelDownloadBatch(
                LocalAiModel.Type.Mnn,
                catalogModel.id,
                DownloadState.Downloading(37),
                isBatch = false,
                workId = "model-work"
            )
            batches.value = listOf(running)
            val model = createViewModel()
            advanceUntilIdle()
            val failure = IllegalStateException("Model download was interrupted")

            // When
            batches.value =
                listOf(running.copy(progress = DownloadState.Error(failure), isRunning = false))
            advanceUntilIdle()

            // Then
            assertEquals(
                ServerSetupState.Modal.Error(checkNotNull(failure.message)),
                model.state.value.modal
            )
            assertEquals(listOf<Throwable>(failure), errors)
            verify(exactly = 1) { storageUsageObserver.notifyChanged() }
            assertFalse(model.state.value.localMnnModels.single { it.id == catalogModel.id }.downloaded)
        }

    /**
     * Sets up the same owned catalog item across startup, refresh, and worker reconciliation.
     *
     * @param downloaded Whether the item is already installed in the app's catalog.
     * @author Dmitriy Moroz
     */
    private fun catalogFixture(downloaded: Boolean): LocalAiModel {
        val item = LocalAiModel.CustomMnn.copy(
            id = "mnn-catalog-model",
            sources = listOf("https://example.test/catalog-model.zip"),
            downloaded = downloaded,
        )
        val models = listOf(LocalAiModel.CustomMnn, item)
        coEvery { getCachedLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns models
        coEvery { refreshLocalModelCatalogUseCase(LocalAiModel.Type.Mnn) } returns LocalModelCatalogResult(
            models
        )
        return item
    }

    /**
     * Binds setup intents and asynchronous work to one test scheduler and its lifecycle cancellation.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(): ServerSetupViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchersProvider = object : DispatchersProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val ui: CoroutineDispatcher = dispatcher
            override val immediate: CoroutineDispatcher = dispatcher
        }
        return ServerSetupViewModel(
            diagnostics = mockk(relaxed = true),
            launchSource = LaunchSource.SETTINGS,
            dispatchersProvider = dispatchersProvider,
            buildInfoProvider = buildInfoProvider,
            getCachedLocalModelCatalogUseCase = getCachedLocalModelCatalogUseCase,
            refreshLocalModelCatalogUseCase = refreshLocalModelCatalogUseCase,
            getConfigurationUseCase = getConfigurationUseCase,
            connectToMnnUseCase = connectToMnnUseCase,
            fetchHuggingFaceModelsUseCase = mockk { coEvery { this@mockk.invoke() } returns emptyList() },
            urlValidator = mockk(relaxed = true),
            stringValidator = mockk(relaxed = true),
            filePathValidator = mockk(relaxed = true),
            connectToA1111UseCase = mockk(relaxed = true),
            connectToSwarmUiUseCase = mockk(relaxed = true),
            connectToHordeUseCase = mockk(relaxed = true),
            connectToHuggingFaceUseCase = mockk(relaxed = true),
            connectToLocalDiffusionUseCase = mockk(relaxed = true),
            connectToMediaPipeUseCase = mockk(relaxed = true),
            connectToSdxlUseCase = mockk(relaxed = true),
            connectToCoreMlUseCase = mockk(relaxed = true),
            connectToBonsaiUseCase = mockk(relaxed = true),
            connectToOpenAiCompatibleUseCase = connectToOpenAiCompatibleUseCase,
            connectToEasyDiffusionUseCase = mockk(relaxed = true),
            connectToOpenAiUseCase = mockk(relaxed = true),
            connectToStabilityAiUseCase = mockk(relaxed = true),
            connectToFalAiUseCase = mockk(relaxed = true),
            connectToArliAiUseCase = mockk(relaxed = true),
            modelDownloadManager = modelDownloadManager,
            deleteModelUseCase = deleteModelUseCase,
            storageUsageObserver = storageUsageObserver,
            linksProvider = mockk(relaxed = true),
            preferenceManager = preferenceManager,
            router = router,
            openAiOAuthGateway = openAiOAuthGateway,
            setServerConfigurationUseCase = mockk(relaxed = true),
            retryAuthorizationStorageUseCase = retryAuthorizationStorage,
            resetAuthorizationCredentialsUseCase = resetAuthorizationCredentials,
            onError = errors::add,
        ).also { viewModel = it }
    }
}
