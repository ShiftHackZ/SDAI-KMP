package com.shifthackz.aisdv1.presentation.settings

import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.appbuild.BuildVersion
import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.ColorToken
import com.shifthackz.aisdv1.domain.entity.DarkThemeToken
import com.shifthackz.aisdv1.domain.entity.Grid
import com.shifthackz.aisdv1.domain.entity.NetworkUsage
import com.shifthackz.aisdv1.domain.entity.NetworkTimeout
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.caching.ClearAppCacheUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalBonsaiModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalCoreMlModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalMediaPipeModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalOnnxModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalSdxlModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.GetAllGalleryUseCase
import com.shifthackz.aisdv1.domain.usecase.sdmodel.GetStableDiffusionModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.sdmodel.SelectStableDiffusionModelUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.ObserveNetworkUsageUseCase
import com.shifthackz.aisdv1.domain.usecase.stabilityai.ObserveStabilityAiCreditsUseCase
import com.shifthackz.aisdv1.presentation.settings.mocks.mockStableDiffusionModels
import com.shifthackz.aisdv1.core.navigation.LaunchSource
import com.shifthackz.aisdv1.core.navigation.router.SettingsRouter
import com.shifthackz.aisdv1.presentation.settings.platform.SettingsPlatformActions
import com.shifthackz.aisdv1.presentation.components.service.storage.StorageUsageObserver
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.mnn.MnnCatalogResult
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetCachedLocalModelCatalogUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalMnnModelsUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnAndroid
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnPlatform
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import com.shifthackz.aisdv1.domain.entity.UpscalerSource
import org.junit.Before
import org.junit.Test

/**
 * Verifies Settings state aggregation, including observed storage/network usage summaries.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val settings = MutableStateFlow(Settings(sdModel = "title_5598"))
    private val stabilityCredits = MutableStateFlow(5598f)
    private val networkUsage = MutableStateFlow(NetworkUsage())
    private val getStableDiffusionModelsUseCase = mockk<GetStableDiffusionModelsUseCase>()
    private val observeStabilityAiCreditsUseCase = mockk<ObserveStabilityAiCreditsUseCase>()
    private val selectStableDiffusionModelUseCase = mockk<SelectStableDiffusionModelUseCase>()
    private val clearAppCacheUseCase = mockk<ClearAppCacheUseCase>()
    private val galleryReads = mockk<GalleryReadGateway>()
    private val getAllGalleryUseCase = mockk<GetAllGalleryUseCase>()
    private val getLocalOnnxModelsUseCase = mockk<GetLocalOnnxModelsUseCase>()
    private val getLocalMediaPipeModelsUseCase = mockk<GetLocalMediaPipeModelsUseCase>()
    private val getLocalSdxlModelsUseCase = mockk<GetLocalSdxlModelsUseCase>()
    private val getLocalCoreMlModelsUseCase = mockk<GetLocalCoreMlModelsUseCase>()
    private val getLocalBonsaiModelsUseCase = mockk<GetLocalBonsaiModelsUseCase>()
    private val getLocalMnnModelsUseCase = mockk<GetLocalMnnModelsUseCase>()
    private val getCachedLocalModelCatalogUseCase = mockk<GetCachedLocalModelCatalogUseCase>()
    private val observeNetworkUsageUseCase = mockk<ObserveNetworkUsageUseCase>()
    private val preferenceManager = mockk<PreferenceManager>(relaxed = true)
    private val router = TestSettingsRouter()
    private val platformActions = TestSettingsPlatformActions()
    private val linksProvider = TestLinksProvider()
    private lateinit var storageUsageObserver: StorageUsageObserver
    private lateinit var dispatchersProvider: DispatchersProvider
    private var viewModelScope: CoroutineScope? = null

    @Before
    fun initialize() {
        mockkStatic(::isServerSourceAvailableOnPlatform)
        every { isServerSourceAvailableOnPlatform(any()) } answers {
            isServerSourceAvailableOnAndroid(firstArg(), arrayOf("arm64-v8a"))
        }
        storageUsageObserver = FakeStorageUsageObserver()
        coEvery { getStableDiffusionModelsUseCase() } returns mockStableDiffusionModels
        coEvery { clearAppCacheUseCase() } returns Unit
        coEvery { getAllGalleryUseCase() } returns emptyList()
        coEvery { galleryReads.storageBytes() } coAnswers { getAllGalleryUseCase().sumOf { it.image.encodeToByteArray().size.toLong() + it.inputImage.encodeToByteArray().size } }
        coEvery { getLocalOnnxModelsUseCase() } returns emptyList()
        coEvery { getLocalMediaPipeModelsUseCase() } returns emptyList()
        coEvery { getLocalSdxlModelsUseCase() } returns emptyList()
        coEvery { getLocalCoreMlModelsUseCase() } returns emptyList()
        coEvery { getLocalBonsaiModelsUseCase() } returns emptyList()
        coEvery { getCachedLocalModelCatalogUseCase(any()) } returns emptyList()
        coEvery { getLocalMnnModelsUseCase() } returns MnnCatalogResult(emptyList())
        every { observeStabilityAiCreditsUseCase() } returns stabilityCredits
        every { observeNetworkUsageUseCase() } returns networkUsage
        every { preferenceManager.observe() } returns settings
        every { preferenceManager.developerMode } returns false
    }

    @After
    fun tearDown() {
        unmockkStatic(::isServerSourceAvailableOnPlatform)
        viewModelScope?.cancel()
        viewModelScope = null
    }

    @Test
    fun `given settings, initialized, expected UI state updated with settings and models`() =
        runTest {
            // Given
            // initialize() supplies title_5598 model selection and test-version build metadata through the
            // existing preference and model stubs.

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val actual = viewModel.state.value
            // Then
            assertEquals(false, actual.loading)
            assertEquals("title_5598", actual.sdModelSelected)
            assertEquals(0f, actual.stabilityAiCredits)
            assertEquals("test-version", actual.appVersion)

        }

    @Test
    fun `given settings with configured upscaler, screen opens, expected active provider in state`() =
        runTest {
            // Given
            every { preferenceManager.upscalerModelId } returns "upscaler_mnn_anime"

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            assertEquals(UpscalerSource.LOCAL_MNN, viewModel.state.value.upscalerSource)
        }

    @Test
    fun `given settings with configured upscaler, selection invalidates preferences, expected provider refreshed independently`() =
        runTest {
            // Given
            every { preferenceManager.upscalerModelId } returns "upscaler_mnn_anime"
            val viewModel = createViewModel()
            advanceUntilIdle()
            val generationProvider = viewModel.state.value.serverSource

            // When
            every { preferenceManager.upscalerModelId } returns "upscaler_esrgan_anime"
            settings.value = settings.value.copy(monitorConnectivity = true)
            advanceUntilIdle()

            // Then
            assertEquals(UpscalerSource.LOCAL_ESRGAN, viewModel.state.value.upscalerSource)
            assertEquals(generationProvider, viewModel.state.value.serverSource)
        }

    @Test
    fun `given settings with configured upscaler, selection is removed, expected no active provider`() =
        runTest {
            // Given
            every { preferenceManager.upscalerModelId } returns "upscaler_mnn_anime"
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            every { preferenceManager.upscalerModelId } returns ""
            settings.value = settings.value.copy(monitorConnectivity = true)
            advanceUntilIdle()

            // Then
            assertNull(viewModel.state.value.upscalerSource)
        }

    @Test
    fun `given settings, provider changed to stability ai, expected credits updated`() = runTest {
        // Given

        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        settings.value = settings.value.copy(source = ServerSource.STABILITY_AI)
        advanceUntilIdle()

        // Then
        assertEquals(5598f, viewModel.state.value.stabilityAiCredits)

    }

    @Test
    fun `given settings, network usage changes, expected settings summary bytes update`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            networkUsage.value = NetworkUsage(
                modelDownloadBytes = 1024L,
                configBytes = 512L,
                inferenceBytes = 2048L,
            )
            advanceUntilIdle()

            // Then
            assertEquals(3584L, viewModel.state.value.networkUsageBytes)

        }

    @Test
    fun `given settings, storage observer notified, expected settings summary bytes update`() =
        runTest {
            // Given

            platformActions.appCacheBytes = 3_221_225_472L
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            assertEquals(3_221_225_472L, viewModel.state.value.storageUsageBytes)

            platformActions.appCacheBytes = 0L
            storageUsageObserver.notifyChanged()
            advanceUntilIdle()

            assertEquals(0L, viewModel.state.value.storageUsageBytes)

        }

    @Test
    fun `given settings, platform hides filesystem residue, expected settings storage summary is empty`() =
        runTest {
            // Given

            platformActions.visibleStorageThresholdBytes = 1024L
            platformActions.appCacheBytes = 64L
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            assertEquals(0L, viewModel.state.value.storageUsageBytes)
            assertEquals(64L, platformActions.appCacheBytes)

        }

    @Test
    fun `given Settings storage summary, MNN catalog and custom snapshots exist, expected only catalog bytes`() =
        runTest {
            // Given
            val catalog = LocalAiModel.CustomMnn.copy(id = "mnn-catalog", downloaded = true)
            coEvery { getLocalMnnModelsUseCase() } returns MnnCatalogResult(
                listOf(catalog, LocalAiModel.CustomMnn.copy(downloaded = true)),
            )
            platformActions.modelBytes.putAll(
                mapOf(
                    catalog.id to 4096L,
                    LocalAiModel.CustomMnn.id to 8192L,
                    "mnn_custom" to 16384L
                ),
            )
            // When
            val viewModel = createViewModel(object : BuildInfoProvider by TestBuildInfoProvider {
                override val type = BuildType.FULL
            })
            advanceUntilIdle()

            // Then
            assertEquals(4096L, viewModel.state.value.storageUsageBytes)
        }

    @Test
    fun `given Settings storage summary, Core ML custom and unknown directories exist, expected only catalog bytes`() =
        runTest {
            // Given
            val catalog = LocalAiModel.CustomCoreMl.copy(id = "coreml-catalog", downloaded = true)
            coEvery { getLocalCoreMlModelsUseCase() } returns listOf(
                catalog, LocalAiModel.CustomCoreMl.copy(downloaded = true),
            )
            platformActions.modelBytes.putAll(
                mapOf(
                    catalog.id to 4096L,
                    LocalAiModel.CustomCoreMl.id to 8192L,
                    "unknown-custom" to 16384L
                ),
            )
            // When
            val viewModel = createViewModel(object : BuildInfoProvider by TestBuildInfoProvider {
                override val type = BuildType.FULL
                override val platform = Platform.IOS
            })
            advanceUntilIdle()

            // Then
            assertEquals(4096L, viewModel.state.value.storageUsageBytes)
        }

    @Test
    fun `given settings, launch url intents, expected platform opens configured urls`() = runTest {
        // Given

        val viewModel = createViewModel()

        // When
        viewModel.processIntent(SettingsIntent.LaunchUrl.OpenPolicy)
        viewModel.processIntent(SettingsIntent.LaunchUrl.OpenSourceCode)
        viewModel.processIntent(SettingsIntent.LaunchUrl.OpenMusicVideo)

        // Then
        assertEquals(
            listOf("https://policy.test", "https://source.test", "https://music.test"),
            platformActions.openedUrls
        )

    }

    @Test
    fun `given settings, background generation enabled and permission granted, expected preference updated`() =
        runTest {
            // Given

            val viewModel = createViewModel()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.BackgroundGeneration(true))
            advanceUntilIdle()

            // Then
            verify { preferenceManager.backgroundGeneration = true }

        }

    @Test
    fun `given settings, denied storage permission, expected manual permission modal`() = runTest {
        // Given

        platformActions.requiresStoragePermissionForMediaStoreOverride = true
        platformActions.storagePermissionGranted = false
        // When
        val viewModel = createViewModel()

        viewModel.processIntent(SettingsIntent.UpdateFlag.SaveToMediaStore(true))
        advanceUntilIdle()

        // Then
        assertTrue(viewModel.state.value.screenModal is SettingsModal.ManualPermission)

    }

    @Test
    fun `given settings, navigation intent, expected router opens server setup from settings`() =
        runTest {
            // Given

            val viewModel = createViewModel()

            // When
            viewModel.processIntent(SettingsIntent.NavigateConfiguration)

            // Then
            assertEquals(LaunchSource.SETTINGS, router.serverSetupSource)

        }

    @Test
    fun `given settings, usage navigation intents, expected router opens standalone usage routes`() =
        runTest {
            // Given

            val viewModel = createViewModel()

            // When
            viewModel.processIntent(SettingsIntent.NavigateStorageUsage)
            viewModel.processIntent(SettingsIntent.NavigateNetworkUsage)

            // Then
            assertEquals(true, router.storageUsageOpened)
            assertEquals(true, router.networkUsageOpened)

        }

    @Test
    fun `given settings, language selected, expected preference updated and modal closed`() =
        runTest {
            // Given

            val viewModel = createViewModel()

            viewModel.processIntent(SettingsIntent.Action.PickLanguage)
            // When
            viewModel.processIntent(SettingsIntent.Action.SetLanguage("uk"))

            // Then
            verify { preferenceManager.languageCode = "uk" }
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)

        }

    @Test
    fun `given performance overlay settings, preference snapshots change, expected switch follows saved choice`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.shouldShowPerformanceOverlay)

            // When
            settings.value = settings.value.copy(shouldShowPerformanceOverlay = false)
            advanceUntilIdle()

            // Then
            assertEquals(false, viewModel.state.value.shouldShowPerformanceOverlay)
        }

    @Test
    fun `given performance overlay settings, switch is disabled then enabled, expected exact choices persisted`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.PerformanceOverlay(false))
            viewModel.processIntent(SettingsIntent.UpdateFlag.PerformanceOverlay(true))
            advanceUntilIdle()

            // Then
            verify(exactly = 1) { preferenceManager.shouldShowPerformanceOverlay = false }
            verify(exactly = 1) { preferenceManager.shouldShowPerformanceOverlay = true }
        }

    @Test
    fun `given settings view model on the information section, Blog is selected, expected blog navigation`() =
        runTest {
            // Given
            val viewModel = createViewModel()

            // When
            viewModel.processIntent(SettingsIntent.NavigateBlog)
            advanceUntilIdle()

            // Then
            assertTrue(router.isBlogOpened)
        }

    @Test
    fun `given separate timeout preferences, both pickers used, expected each change persisted independently`() =
        runTest {
            // Given
            settings.value = settings.value.copy(
                generationRequestTimeout = NetworkTimeout.TEN_MINUTES,
                connectionTimeout = NetworkTimeout.FIVE_MINUTES,
            )
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.PickConnectionTimeout)
            val connectionPicker = viewModel.state.value.screenModal
            viewModel.processIntent(SettingsIntent.SetConnectionTimeout(NetworkTimeout.TWO_MINUTES))
            viewModel.processIntent(SettingsIntent.PickGenerationTimeout)
            val generationPicker = viewModel.state.value.screenModal
            viewModel.processIntent(SettingsIntent.SetGenerationTimeout(NetworkTimeout.NO_LIMIT))

            // Then
            assertEquals(
                SettingsModal.ConnectionTimeout(NetworkTimeout.FIVE_MINUTES, true),
                connectionPicker
            )
            assertEquals(
                SettingsModal.GenerationTimeout(NetworkTimeout.TEN_MINUTES),
                generationPicker
            )
            verify(exactly = 1) { preferenceManager.connectionTimeout = NetworkTimeout.TWO_MINUTES }
            verify(exactly = 1) {
                preferenceManager.generationRequestTimeout = NetworkTimeout.NO_LIMIT
            }
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)
        }

    @Test
    fun `given cached files shown in storage summary, cache removal confirmed, expected summary refreshed`() =
        runTest {
            // Given
            platformActions.appCacheBytes = 8192L
            coEvery { clearAppCacheUseCase() } coAnswers { platformActions.clearAppCache() }
            val viewModel = createViewModel()
            advanceUntilIdle()
            assertEquals(8192L, viewModel.state.value.storageUsageBytes)
            viewModel.processIntent(SettingsIntent.Action.ClearAppCache.Request)
            assertEquals(SettingsModal.ClearAppCache, viewModel.state.value.screenModal)

            // When
            viewModel.processIntent(SettingsIntent.Action.ClearAppCache.Confirm)
            val workingModal = viewModel.state.value.screenModal
            advanceUntilIdle()

            // Then
            assertEquals(SettingsModal.Communicating, workingModal)
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)
            assertEquals(0L, viewModel.state.value.storageUsageBytes)
            coVerify(exactly = 1) { clearAppCacheUseCase() }
        }

    @Test
    fun `given settings model chooser, model selection fails, expected chooser closes with previous model retained`() =
        runTest {
            // Given
            val model = "title_5599"
            coEvery { selectStableDiffusionModelUseCase(model) } throws IllegalStateException("Model selection failed")
            val viewModel = createViewModel()
            advanceUntilIdle()
            val previousModel = viewModel.state.value.sdModelSelected
            viewModel.processIntent(SettingsIntent.SdModel.OpenChooser)

            // When
            viewModel.processIntent(SettingsIntent.SdModel.Select(model))
            val workingModal = viewModel.state.value.screenModal
            advanceUntilIdle()

            // Then
            assertEquals(SettingsModal.Communicating, workingModal)
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)
            assertEquals(previousModel, viewModel.state.value.sdModelSelected)
            coVerify(exactly = 1) { selectStableDiffusionModelUseCase(model) }
        }

    @Test
    fun `given notification permission denied, background generation enabled, expected permission prompt without saving toggle`() =
        runTest {
            // Given
            platformActions.notificationPermissionGranted = false
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.BackgroundGeneration(true))
            advanceUntilIdle()

            // Then
            assertTrue(viewModel.state.value.screenModal is SettingsModal.ManualPermission)
            verify(exactly = 0) { preferenceManager.backgroundGeneration = true }
        }

    @Test
    fun `given Android can save media without legacy permission, Save to media is enabled then disabled, expected immediate persistence both ways`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.SaveToMediaStore(true))
            val isEnabled = viewModel.state.value.saveToMediaStore
            viewModel.processIntent(SettingsIntent.UpdateFlag.SaveToMediaStore(false))

            // Then
            assertTrue(isEnabled)
            assertFalse(viewModel.state.value.saveToMediaStore)
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)
            verify(exactly = 1) { preferenceManager.saveToMediaStore = true }
            verify(exactly = 1) { preferenceManager.saveToMediaStore = false }
            assertEquals(0, platformActions.storagePermissionRequests)
        }

    @Test
    fun `given Android storage permission is required, the permission is granted, expected media preference saved after request`() =
        runTest {
            // Given
            platformActions.requiresStoragePermissionForMediaStoreOverride = true
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.SaveToMediaStore(true))
            advanceUntilIdle()

            // Then
            assertEquals(1, platformActions.storagePermissionRequests)
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)
            verify(exactly = 1) { preferenceManager.saveToMediaStore = true }
        }

    @Test
    fun `given a device cannot run background generation, a saved enabled preference is loaded, expected unsupported toggle cleared`() =
        runTest {
            // Given
            platformActions.isBackgroundGenerationSupported = false
            settings.value = settings.value.copy(backgroundGeneration = true)
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.BackgroundGeneration(true))
            advanceUntilIdle()

            // Then
            assertFalse(viewModel.state.value.backgroundGeneration)
            assertFalse(viewModel.state.value.backgroundGenerationAvailable)
            verify(exactly = 2) { preferenceManager.backgroundGeneration = false }
            verify(exactly = 0) { preferenceManager.backgroundGeneration = true }
            assertEquals(0, platformActions.notificationPermissionRequests)
        }

    @Test
    fun `given Android background generation is active, its toggle is disabled, expected immediate update without permission request`() =
        runTest {
            // Given
            settings.value = settings.value.copy(backgroundGeneration = true)
            val viewModel = createViewModel()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.backgroundGeneration)

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.BackgroundGeneration(false))

            // Then
            assertFalse(viewModel.state.value.backgroundGeneration)
            verify(exactly = 1) { preferenceManager.backgroundGeneration = false }
            assertEquals(0, platformActions.notificationPermissionRequests)
        }

    @Test
    fun `given Settings shows generation and monitoring options, user updates them, expected independent preferences persisted`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.AdvancedFormVisibility(true))
            viewModel.processIntent(SettingsIntent.UpdateFlag.AutoSaveResult(false))
            viewModel.processIntent(SettingsIntent.UpdateFlag.DimScreen(false))
            viewModel.processIntent(SettingsIntent.UpdateFlag.MonitorConnection(true))
            viewModel.processIntent(SettingsIntent.UpdateFlag.NNAPI(true))
            viewModel.processIntent(SettingsIntent.UpdateFlag.TaggedInput(true))

            // Then
            verify(exactly = 1) {
                preferenceManager.formAdvancedOptionsAlwaysShow = true
                preferenceManager.autoSaveAiResults = false
                preferenceManager.shouldDimScreen = false
                preferenceManager.monitorConnectivity = true
                preferenceManager.localOnnxUseNNAPI = true
                preferenceManager.formPromptTaggedInput = true
            }
        }

    @Test
    fun `given system theme and palette options are visible, custom appearance is selected, expected settings store the chosen modes and tokens`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            val palette = ColorToken.entries.last()
            val theme = DarkThemeToken.MOCHA

            // When
            viewModel.processIntent(SettingsIntent.UpdateFlag.DynamicColors(false))
            viewModel.processIntent(SettingsIntent.UpdateFlag.SystemDarkTheme(false))
            viewModel.processIntent(SettingsIntent.UpdateFlag.DarkTheme(true))
            viewModel.processIntent(SettingsIntent.NewColorToken(palette))
            viewModel.processIntent(SettingsIntent.NewDarkThemeToken(theme))

            // Then
            verify(exactly = 1) {
                preferenceManager.designUseSystemColorPalette = false
                preferenceManager.designUseSystemDarkTheme = false
                preferenceManager.designDarkTheme = true
                preferenceManager.designColorToken = palette.name
                preferenceManager.designDarkThemeToken = theme.name
            }
        }

    @Test
    fun `given Settings gallery uses two columns, a new grid is picked, expected preference written and chooser dismissed`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.processIntent(SettingsIntent.Action.GalleryGrid.Pick)
            assertEquals(SettingsModal.GalleryGrid(Grid.Fixed2), viewModel.state.value.screenModal)

            // When
            viewModel.processIntent(SettingsIntent.Action.GalleryGrid.Set(Grid.Fixed4))

            // Then
            verify(exactly = 1) { preferenceManager.galleryGrid = Grid.Fixed4 }
            assertEquals(SettingsModal.None, viewModel.state.value.screenModal)
        }

    @Test
    fun `given the Settings developer option is locked, the version row is tapped seven times, expected one unlock notification`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            repeat(6) { viewModel.processIntent(SettingsIntent.Action.AppVersion) }
            assertEquals(0, platformActions.unlockNotifications)

            // When
            viewModel.processIntent(SettingsIntent.Action.AppVersion)

            // Then
            verify(exactly = 1) { preferenceManager.developerMode = true }
            assertEquals(1, platformActions.unlockNotifications)
        }

    /**
     * Uses one scheduler for observing stored settings, changing permissions and publishing state.
     *
     * @param buildInfoProvider Build description and availability rules for the selected platform.
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(
        buildInfoProvider: BuildInfoProvider = TestBuildInfoProvider,
    ): SettingsViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        dispatchersProvider = object : DispatchersProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val ui: CoroutineDispatcher = dispatcher
            override val immediate: CoroutineDispatcher = dispatcher
        }
        viewModelScope = CoroutineScope(SupervisorJob() + dispatcher)
        return SettingsViewModel(
            galleryReads = galleryReads,
            diagnostics = mockk(relaxed = true),
            dispatchersProvider = dispatchersProvider,
            getStableDiffusionModelsUseCase = getStableDiffusionModelsUseCase,
            observeStabilityAiCreditsUseCase = observeStabilityAiCreditsUseCase,
            selectStableDiffusionModelUseCase = selectStableDiffusionModelUseCase,
            clearAppCacheUseCase = clearAppCacheUseCase,
            getLocalOnnxModelsUseCase = getLocalOnnxModelsUseCase,
            getLocalMediaPipeModelsUseCase = getLocalMediaPipeModelsUseCase,
            getLocalSdxlModelsUseCase = getLocalSdxlModelsUseCase,
            getLocalCoreMlModelsUseCase = getLocalCoreMlModelsUseCase,
            getLocalBonsaiModelsUseCase = getLocalBonsaiModelsUseCase,
            getLocalMnnModelsUseCase = getLocalMnnModelsUseCase,
            getCachedLocalModelCatalogUseCase = getCachedLocalModelCatalogUseCase,
            observeNetworkUsageUseCase = observeNetworkUsageUseCase,
            storageUsageObserver = storageUsageObserver,
            preferenceManager = preferenceManager,
            debugMenuAccessor = DebugMenuAccessorImpl(preferenceManager),
            buildInfoProvider = buildInfoProvider,
            linksProvider = linksProvider,
            router = router,
            platformActions = platformActions,
        )
    }
}

private object TestBuildInfoProvider : BuildInfoProvider {
    override val isDebug: Boolean = true
    override val buildNumber: Int = 5598
    override val version: BuildVersion = BuildVersion()
    override val type: BuildType = BuildType.FOSS
    override val platform: Platform = Platform.ANDROID

    override fun toString(): String = "test-version"
}

private class TestSettingsRouter : SettingsRouter {
    override fun navigateToUpscalerSetup() = Unit
    override fun navigateToFaq() = Unit

    var isBlogOpened = false
        private set

    override fun navigateToBlog() {
        isBlogOpened = true
    }

    override fun navigateToWebUi() = Unit
    override fun navigateToCivitai() = Unit

    override fun navigateToBackup() = Unit

    var serverSetupSource: LaunchSource? = null
    var storageUsageOpened = false
    var networkUsageOpened = false

    override fun openDrawer() = Unit

    override fun closeDrawer() = Unit

    override fun navigateBack() = Unit

    override fun navigateToServerSetup(source: LaunchSource) {
        serverSetupSource = source
    }

    override fun navigateToBenchmark() = Unit

    override fun navigateToStorageUsage() {
        storageUsageOpened = true
    }

    override fun navigateToNetworkUsage() {
        networkUsageOpened = true
    }

    override fun navigateToDebugMenu() = Unit

    override fun navigateToDonate() = Unit

    override fun navigateToOnBoarding(source: LaunchSource) = Unit
}

private class TestSettingsPlatformActions : SettingsPlatformActions {
    var requiresStoragePermissionForMediaStoreOverride = false
    var storagePermissionGranted = true
    var notificationPermissionGranted = true
    var isBackgroundGenerationSupported = true
    var storagePermissionRequests = 0
        private set
    var notificationPermissionRequests = 0
        private set
    var unlockNotifications = 0
        private set
    var appCacheBytes = 0L
    var visibleStorageThresholdBytes = 0L
    val modelBytes = mutableMapOf<String, Long>()
    val openedUrls = mutableListOf<String>()

    override val requiresStoragePermissionForMediaStore: Boolean
        get() = requiresStoragePermissionForMediaStoreOverride
    override val supportsBackgroundGeneration: Boolean
        get() = isBackgroundGenerationSupported
    override val supportsConnectionTimeout: Boolean = true
    override val isNnapiAvailable: Boolean = true
    override val backgroundGenerationWarningKey = "settings_item_background_generation_warning"

    override suspend fun requestStoragePermission(): Boolean {
        storagePermissionRequests++
        return storagePermissionGranted
    }

    override suspend fun requestNotificationPermission(): Boolean {
        notificationPermissionRequests++
        return notificationPermissionGranted
    }

    override fun mapStorageBytesForUi(bytes: Long): Long {
        val safeBytes = bytes.coerceAtLeast(0L)
        return if (safeBytes < visibleStorageThresholdBytes) 0L else safeBytes
    }

    override suspend fun getAppCacheBytes(): Long = appCacheBytes

    override suspend fun clearAppCache() {
        appCacheBytes = 0L
    }


    override suspend fun getDownloadedModelsBytes(modelIds: List<String>): Long =
        modelIds.distinct().sumOf { modelBytes[it] ?: 0L }

    override fun openUrl(url: String) {
        openedUrls += url
    }

    override fun shareLogFile() = Unit

    override fun showDeveloperModeUnlocked() {
        unlockNotifications++
    }

    override fun openAppSettings() = Unit
}

private class TestLinksProvider : LinksProvider {
    override val hordeUrl = ""
    override val hordeSignUpUrl = ""
    override val huggingFaceUrl = ""
    override val openAiInfoUrl = ""
    override val stabilityAiInfoUrl = ""
    override val falAiInfoUrl = ""
    override val arliAiInfoUrl = ""
    override val privacyPolicyUrl = "https://policy.test"
    override val donateUrl = ""
    override val musicVideoUrl = "https://music.test"
    override val projectWebsiteUrl = "https://project.test"
    override val developerWebsiteUrl = "https://developer.test"
    override val gitHubSourceUrl = "https://source.test"
    override val licenseUrl = "https://license.test"
    override val setupInstructionsUrl = ""
    override val swarmUiInfoUrl = ""
    override val demoModeUrl = ""
    override val telegramCommunityUrl = "https://telegram.test"
    override val discordCommunityUrl = "https://discord.test"
    override val linkedInCommunityUrl = "https://linkedin.test"
}
