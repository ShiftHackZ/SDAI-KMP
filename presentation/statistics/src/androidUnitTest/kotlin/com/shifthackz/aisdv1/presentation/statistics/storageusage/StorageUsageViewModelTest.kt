package com.shifthackz.aisdv1.presentation.statistics.storageusage

import com.shifthackz.aisdv1.presentation.statistics.FakeStorageUsageObserver

import com.shifthackz.aisdv1.domain.entity.mnn.MnnCatalogResult
import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.appbuild.BuildVersion
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthIdentity
import com.shifthackz.aisdv1.presentation.statistics.mocks.mockAiGenerationResult
import com.shifthackz.aisdv1.domain.usecase.downloadable.DeleteModelUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalBonsaiModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalCoreMlModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalMediaPipeModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalOnnxModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalSdxlModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.DeleteAllGalleryUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.GetAllGalleryUseCase
import com.shifthackz.aisdv1.core.navigation.router.StorageUsageRouter
import com.shifthackz.aisdv1.presentation.statistics.storageusage.platform.StorageUsagePlatformActions
import com.shifthackz.aisdv1.presentation.components.model.UsageCategory
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetCachedLocalModelCatalogUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.GetLocalMnnModelsUseCase
import io.mockk.coVerify
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.every
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnAndroid
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnPlatform
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Verifies storage usage loading, confirmation dialogs, and observer-driven refreshes.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StorageUsageViewModelTest {

    private val galleryReads = mockk<GalleryReadGateway>()
    private val getAllGalleryUseCase = mockk<GetAllGalleryUseCase>()
    private val deleteAllGalleryUseCase = mockk<DeleteAllGalleryUseCase>()
    private val getLocalOnnxModelsUseCase = mockk<GetLocalOnnxModelsUseCase>()
    private val getLocalMediaPipeModelsUseCase = mockk<GetLocalMediaPipeModelsUseCase>()
    private val getLocalSdxlModelsUseCase = mockk<GetLocalSdxlModelsUseCase>()
    private val getLocalCoreMlModelsUseCase = mockk<GetLocalCoreMlModelsUseCase>()
    private val getLocalBonsaiModelsUseCase = mockk<GetLocalBonsaiModelsUseCase>()
    private val getLocalMnnModelsUseCase = mockk<GetLocalMnnModelsUseCase>()
    private val getCachedLocalModelCatalogUseCase = mockk<GetCachedLocalModelCatalogUseCase>()
    private val deleteModelUseCase = mockk<DeleteModelUseCase>()
    private val storageUsageObserver = FakeStorageUsageObserver()
    private val errors = mutableListOf<Throwable>()
    private val router = TestStorageUsageRouter()
    private val platformActions = TestStorageUsagePlatformActions()
    private var onnxModels = emptyList<LocalAiModel>()
    private lateinit var dispatchersProvider: DispatchersProvider
    private var viewModelScope: CoroutineScope? = null

    @Before
    fun initialize() {
        mockkStatic(::isServerSourceAvailableOnPlatform)
        every { isServerSourceAvailableOnPlatform(any()) } answers {
            isServerSourceAvailableOnAndroid(firstArg(), arrayOf("arm64-v8a"))
        }
        coEvery { getAllGalleryUseCase() } returns emptyList()
        coEvery { galleryReads.storageBytes() } coAnswers { getAllGalleryUseCase().sumOf { it.image.encodeToByteArray().size.toLong() + it.inputImage.encodeToByteArray().size } }
        coEvery { deleteAllGalleryUseCase() } returns Unit
        coEvery { getLocalOnnxModelsUseCase() } answers { onnxModels }
        coEvery { getLocalMediaPipeModelsUseCase() } returns emptyList()
        coEvery { getLocalSdxlModelsUseCase() } returns emptyList()
        coEvery { getLocalCoreMlModelsUseCase() } returns emptyList()
        coEvery { getLocalBonsaiModelsUseCase() } returns emptyList()
        coEvery { getCachedLocalModelCatalogUseCase(any()) } returns emptyList()
        coEvery { getLocalMnnModelsUseCase() } returns MnnCatalogResult(emptyList())
        coEvery { deleteModelUseCase(any()) } returns Unit
    }

    @After
    fun tearDown() {
        unmockkStatic(::isServerSourceAvailableOnPlatform)
        viewModelScope?.cancel()
        viewModelScope = null
        onnxModels = emptyList()
        platformActions.reset()
        router.backInvocations = 0
    }

    @Test
    fun `given storage usage, gallery usage is refreshed, expected compatible and OAuth image bytes contribute to totals`() =
        runTest {
            // Given

            val image =
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jO0sAAAAASUVORK5CYII="
            val compatible = mockAiGenerationResult.copy(
                id = 1L, image = image, inputImage = "", modelName = "gpt-image-2",
            )
            val oauth = compatible.copy(
                id = 2L, openAiOAuthIdentity = OpenAiOAuthIdentity("test-account", "test-revision"),
            )
            coEvery { getAllGalleryUseCase() } returns listOf(compatible, oauth)

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val galleryBytes =
                viewModel.state.value.usage.items.first { it.category == UsageCategory.GALLERY }.bytes
            // Then
            assertEquals(image.encodeToByteArray().size * 2L, galleryBytes)
            assertEquals(galleryBytes, viewModel.state.value.usage.totalBytes)

        }

    @Test
    fun `given storage usage, initialized, expected real storage usage loaded`() = runTest {
        // Given

        platformActions.appCacheBytes = 2048L
        // When
        val viewModel = createViewModel()
        advanceUntilIdle()

        val actual = viewModel.state.value.usage
        // Then
        assertEquals(false, actual.loading)
        assertEquals(2048L, actual.totalBytes)
        assertEquals(2048L, actual.items.first { it.category == UsageCategory.CACHE }.bytes)

    }

    @Test
    fun `given selected storage category, selection is cleared, expected total without deleting storage`() =
        runTest {
            // Given
            platformActions.appCacheBytes = 2048L
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.processIntent(StorageUsageIntent.SelectCategory(UsageCategory.CACHE))
            assertEquals(UsageCategory.CACHE, viewModel.state.value.usage.selectedCategory)

            // When
            viewModel.processIntent(StorageUsageIntent.SelectCategory(null))

            // Then
            assertEquals(null, viewModel.state.value.usage.selectedCategory)
            assertEquals(2048L, viewModel.state.value.usage.totalBytes)
            assertEquals(2048L, platformActions.appCacheBytes)
        }

    @Test
    fun `given storage usage, clear all requested, expected confirmation before deleting cache`() =
        runTest {
            // Given

            platformActions.appCacheBytes = 2048L
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(StorageUsageIntent.RequestClearAll)
            advanceUntilIdle()

            val modal = viewModel.state.value.screenModal
            // Then
            assertTrue(modal is StorageUsageModal.ClearAll)
            assertEquals(2048L, platformActions.appCacheBytes)

            // When
            viewModel.processIntent(
                StorageUsageIntent.ConfirmClearAll(
                    categories = (modal as StorageUsageModal.ClearAll).items.map { it.category },
                ),
            )
            // Then
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertEquals(true, viewModel.state.value.usage.loading)
            advanceUntilIdle()

            assertEquals(0L, platformActions.appCacheBytes)
            assertEquals(0L, viewModel.state.value.usage.totalBytes)

        }

    @Test
    fun `given storage usage, category clear requested, expected confirmation before deleting cache`() =
        runTest {
            // Given

            platformActions.appCacheBytes = 1024L
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(StorageUsageIntent.RequestClearCategory(UsageCategory.CACHE))
            advanceUntilIdle()

            val modal = viewModel.state.value.screenModal
            // Then
            assertTrue(modal is StorageUsageModal.ClearCategory)
            assertEquals(1024L, (modal as StorageUsageModal.ClearCategory).item.bytes)

            // When
            viewModel.processIntent(StorageUsageIntent.ConfirmClearCategory(UsageCategory.CACHE))
            // Then
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertEquals(true, viewModel.state.value.usage.loading)
            advanceUntilIdle()

            assertEquals(0L, platformActions.appCacheBytes)
            assertEquals(0L, viewModel.state.value.usage.totalBytes)

        }

    @Test
    fun `given storage usage, downloaded model appears, expected observer reloads storage usage`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            assertEquals(0L, viewModel.state.value.usage.totalBytes)

            onnxModels = listOf(downloadedModel("onnx-1", LocalAiModel.Type.ONNX))
            platformActions.modelBytes["onnx-1"] = 4096L
            // When
            storageUsageObserver.notifyChanged()
            advanceUntilIdle()

            // Then
            val actual = viewModel.state.value.usage
            assertEquals(4096L, actual.totalBytes)
            assertEquals(
                4096L,
                actual.items.first { it.category == UsageCategory.MODELS_ONNX }.bytes
            )

        }

    @Test
    fun `given storage usage, platform hides filesystem residue, expected usage UI remains empty`() =
        runTest {
            // Given

            platformActions.visibleStorageThresholdBytes = 1024L
            platformActions.appCacheBytes = 64L
            onnxModels = listOf(downloadedModel("onnx-residue", LocalAiModel.Type.ONNX))
            platformActions.modelBytes["onnx-residue"] = 64L
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val actual = viewModel.state.value.usage

            // Then
            assertEquals(0L, actual.totalBytes)
            assertEquals(0L, actual.items.first { it.category == UsageCategory.CACHE }.bytes)
            assertEquals(0L, actual.items.first { it.category == UsageCategory.MODELS_ONNX }.bytes)
            assertEquals(64L, platformActions.appCacheBytes)
            assertEquals(64L, platformActions.modelBytes.getValue("onnx-residue"))

        }

    @Test
    fun `given storage accounting, every Android provider has custom models, expected zero managed model bytes`() =
        runTest {
            // Given
            val customs = listOf(
                LocalAiModel.CustomOnnx, LocalAiModel.CustomMediaPipe, LocalAiModel.CustomSdxl,
                LocalAiModel.CustomBonsai, LocalAiModel.CustomMnn,
            ).map { it.copy(downloaded = true) }
            onnxModels = listOf(customs[0])
            coEvery { getLocalMediaPipeModelsUseCase() } returns listOf(customs[1])
            coEvery { getLocalSdxlModelsUseCase() } returns listOf(customs[2])
            coEvery { getLocalBonsaiModelsUseCase() } returns listOf(customs[3])
            coEvery { getLocalMnnModelsUseCase() } returns MnnCatalogResult(listOf(customs[4]))
            customs.forEach { platformActions.modelBytes[it.id] = 8192L }
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            assertEquals(0L, viewModel.state.value.usage.totalBytes)
            assertTrue(viewModel.state.value.usage.items.all { it.modelIds.isEmpty() })
        }

    @Test
    fun `given MNN storage category, catalog and custom snapshots exist, expected only catalog counted and cleared`() =
        runTest {
            // Given
            val catalog = downloadedModel("mnn-catalog", LocalAiModel.Type.Mnn)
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
            val viewModel = createViewModel()
            advanceUntilIdle()

            val item =
                viewModel.state.value.usage.items.first { it.category == UsageCategory.MODELS_MNN }
            // Then
            assertEquals(4096L, item.bytes)
            assertEquals(listOf(catalog.id), item.modelIds)
            assertEquals(4096L, viewModel.state.value.usage.totalBytes)
            // When
            viewModel.processIntent(StorageUsageIntent.ConfirmClearCategory(UsageCategory.MODELS_MNN))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { deleteModelUseCase(catalog.id) }
            coVerify(exactly = 0) { deleteModelUseCase(LocalAiModel.CustomMnn.id) }
            coVerify(exactly = 0) { deleteModelUseCase("mnn_custom") }
        }

    @Test
    fun `given Core ML storage category, custom and unknown directories exist, expected only catalog counted and cleared`() =
        runTest {
            // Given
            val catalog = downloadedModel("coreml-catalog", LocalAiModel.Type.CoreMl)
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
                override val platform = Platform.IOS
            })
            advanceUntilIdle()

            val item =
                viewModel.state.value.usage.items.first { it.category == UsageCategory.MODELS_CORE_ML }
            // Then
            assertEquals(4096L, item.bytes)
            assertEquals(listOf(catalog.id), item.modelIds)
            // When
            viewModel.processIntent(StorageUsageIntent.ConfirmClearAll(listOf(UsageCategory.MODELS_CORE_ML)))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { deleteModelUseCase(catalog.id) }
            coVerify(exactly = 0) { deleteModelUseCase(LocalAiModel.CustomCoreMl.id) }
            coVerify(exactly = 0) { deleteModelUseCase("unknown-custom") }
        }

    @Test
    fun `given storage usage, back intent, expected router navigates back`() = runTest {
        // Given

        val viewModel = createViewModel()

        // When
        viewModel.processIntent(StorageUsageIntent.NavigateBack)

        // Then
        assertEquals(1, router.backInvocations)

    }

    @Test
    fun `given storage has no enabled rows, clear requests are submitted, expected no confirmation or deletion`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(StorageUsageIntent.RequestClearCategory(UsageCategory.GALLERY))
            viewModel.processIntent(StorageUsageIntent.RequestClearAll)
            advanceUntilIdle()

            // Then
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertEquals(0L, viewModel.state.value.usage.totalBytes)
            coVerify(exactly = 0) { deleteAllGalleryUseCase() }
            coVerify(exactly = 0) { deleteModelUseCase(any()) }
        }

    @Test
    fun `given a storage confirmation was opened, the user dismisses it, expected cache retained and dialog closed`() =
        runTest {
            // Given
            platformActions.appCacheBytes = 2048
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.processIntent(StorageUsageIntent.RequestClearCategory(UsageCategory.CACHE))

            // When
            viewModel.processIntent(StorageUsageIntent.DismissDialog)
            advanceUntilIdle()

            // Then
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertEquals(2048L, viewModel.state.value.usage.totalBytes)
            assertEquals(2048L, platformActions.appCacheBytes)
        }

    @Test
    fun `given storage usage is open, a traffic category is selected and cleared, expected storage state and deletion unchanged`() =
        runTest {
            // Given
            platformActions.appCacheBytes = 2048
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(StorageUsageIntent.SelectCategory(UsageCategory.TRAFFIC_INFERENCE))
            viewModel.processIntent(StorageUsageIntent.RequestClearCategory(UsageCategory.TRAFFIC_INFERENCE))
            viewModel.processIntent(StorageUsageIntent.ConfirmClearCategory(UsageCategory.TRAFFIC_INFERENCE))
            advanceUntilIdle()

            // Then
            assertNull(viewModel.state.value.usage.selectedCategory)
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertEquals(2048L, platformActions.appCacheBytes)
            coVerify(exactly = 0) { deleteAllGalleryUseCase() }
            coVerify(exactly = 0) { deleteModelUseCase(any()) }
        }

    @Test
    fun `given gallery storage is selected for clearing, the database delete fails, expected measured usage retained and loading cleared`() =
        runTest {
            // Given
            coEvery { getAllGalleryUseCase() } returns listOf(mockAiGenerationResult.copy(image = "aW1hZ2U="))
            val failure = IllegalStateException("Gallery database is unavailable")
            coEvery { deleteAllGalleryUseCase() } throws failure
            val viewModel = createViewModel()
            advanceUntilIdle()
            val previous = viewModel.state.value.usage.totalBytes
            viewModel.processIntent(StorageUsageIntent.RequestClearCategory(UsageCategory.GALLERY))

            // When
            viewModel.processIntent(StorageUsageIntent.ConfirmClearCategory(UsageCategory.GALLERY))
            advanceUntilIdle()

            // Then
            assertTrue(previous > 0)
            assertEquals(previous, viewModel.state.value.usage.totalBytes)
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertFalse(viewModel.state.value.usage.loading)
            assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given cache and gallery have stored data, only the gallery is confirmed, expected cache left alone and gallery usage refreshed`() =
        runTest {
            // Given
            platformActions.appCacheBytes = 2048
            var galleryBytes = 512L
            coEvery { galleryReads.storageBytes() } answers { galleryBytes }
            coEvery { deleteAllGalleryUseCase() } coAnswers { galleryBytes = 0L }
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(StorageUsageIntent.ConfirmClearAll(listOf(UsageCategory.GALLERY)))
            advanceUntilIdle()

            // Then
            assertFalse(viewModel.state.value.usage.loading)
            assertEquals(2048L, viewModel.state.value.usage.totalBytes)
            assertEquals(2048L, platformActions.appCacheBytes)
            coVerify(exactly = 1) { deleteAllGalleryUseCase() }
            coVerify(exactly = 0) { deleteModelUseCase(any()) }
        }

    @Test
    fun `given gallery deletion in a confirmed bulk clear fails, the action completes, expected previous totals and error reported`() =
        runTest {
            // Given
            coEvery { galleryReads.storageBytes() } returns 512
            val failure = IllegalStateException("Failed to clear gallery")
            coEvery { deleteAllGalleryUseCase() } throws failure
            val viewModel = createViewModel()
            advanceUntilIdle()
            val previous = viewModel.state.value.usage.totalBytes

            // When
            viewModel.processIntent(StorageUsageIntent.ConfirmClearAll(listOf(UsageCategory.GALLERY)))
            advanceUntilIdle()

            // Then
            assertEquals(previous, viewModel.state.value.usage.totalBytes)
            assertFalse(viewModel.state.value.usage.loading)
            assertEquals(StorageUsageModal.None, viewModel.state.value.screenModal)
            assertEquals(listOf(failure), errors)
        }

    /**
     * Runs the storage observer and ViewModel jobs on the same test scheduler.
     *
     * @param buildInfoProvider Platform and build capabilities used for catalog filtering.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(
        buildInfoProvider: BuildInfoProvider = TestBuildInfoProvider,
    ): StorageUsageViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        dispatchersProvider = object : DispatchersProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val ui: CoroutineDispatcher = dispatcher
            override val immediate: CoroutineDispatcher = dispatcher
        }
        viewModelScope = CoroutineScope(SupervisorJob() + dispatcher)
        return StorageUsageViewModel(
            galleryReads = galleryReads,
            diagnostics = mockk(relaxed = true),
            dispatchersProvider = dispatchersProvider,
            deleteAllGalleryUseCase = deleteAllGalleryUseCase,
            getLocalOnnxModelsUseCase = getLocalOnnxModelsUseCase,
            getLocalMediaPipeModelsUseCase = getLocalMediaPipeModelsUseCase,
            getLocalSdxlModelsUseCase = getLocalSdxlModelsUseCase,
            getLocalCoreMlModelsUseCase = getLocalCoreMlModelsUseCase,
            getLocalMnnModelsUseCase = getLocalMnnModelsUseCase,
            getCachedLocalModelCatalogUseCase = getCachedLocalModelCatalogUseCase,
            getLocalBonsaiModelsUseCase = getLocalBonsaiModelsUseCase,
            deleteModelUseCase = deleteModelUseCase,
            storageUsageObserver = storageUsageObserver,
            buildInfoProvider = buildInfoProvider,
            router = router,
            platformActions = platformActions,
            onError = { errors += it },
        )
    }
}

/**
 * Creates a downloaded local AI model fixture for storage usage aggregation tests.
 *
 * @param id Stable local model identifier used by the storage usage row.
 * @param type Local model provider type used to group storage categories.
 *
 * @author Dmitriy Moroz
 */
private fun downloadedModel(
    id: String,
    type: LocalAiModel.Type,
) = LocalAiModel(
    id = id,
    type = type,
    name = id,
    size = "1 MB",
    sources = emptyList(),
    downloaded = true,
)

/**
 * Full-build test provider so all local model categories are allowed during storage tests.
 *
 * @author Dmitriy Moroz
 */
private object TestBuildInfoProvider : BuildInfoProvider {
    override val isDebug: Boolean = true
    override val buildNumber: Int = 5598
    override val version: BuildVersion = BuildVersion()
    override val type: BuildType = BuildType.FULL
    override val platform: Platform = Platform.ANDROID
}

/**
 * Router spy used to assert standalone screen back navigation.
 *
 * @author Dmitriy Moroz
 */
private class TestStorageUsageRouter : StorageUsageRouter {
    var backInvocations = 0

    override fun navigateBack() {
        backInvocations++
    }
}

/**
 * In-memory platform bridge that lets tests mutate cache and model sizes deterministically.
 *
 * @author Dmitriy Moroz
 */
private class TestStorageUsagePlatformActions : StorageUsagePlatformActions {
    var appCacheBytes = 0L
    var visibleStorageThresholdBytes = 0L
    val modelBytes = mutableMapOf<String, Long>()

    override fun mapStorageBytesForUi(bytes: Long): Long {
        val safeBytes = bytes.coerceAtLeast(0L)
        return if (safeBytes < visibleStorageThresholdBytes) 0L else safeBytes
    }

    override suspend fun getAppCacheBytes(): Long = appCacheBytes

    override suspend fun clearAppCache() {
        appCacheBytes = 0L
    }


    override suspend fun getDownloadedModelsBytes(modelIds: List<String>): Long =
        modelIds.distinct().sumOf { id -> modelBytes[id] ?: 0L }

    fun reset() {
        appCacheBytes = 0L
        visibleStorageThresholdBytes = 0L
        modelBytes.clear()
    }
}
