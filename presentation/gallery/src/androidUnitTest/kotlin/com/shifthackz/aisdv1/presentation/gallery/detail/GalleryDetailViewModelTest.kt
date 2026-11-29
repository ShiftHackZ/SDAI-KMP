package com.shifthackz.aisdv1.presentation.gallery.detail

import androidx.lifecycle.viewModelScope
import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import com.shifthackz.aisdv1.presentation.gallery.mocks.mockGalleryMemoryBudget
import com.shifthackz.aisdv1.presentation.gallery.mocks.toGalleryMetadata
import io.mockk.every
import kotlinx.coroutines.flow.emptyFlow
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.appbuild.BuildVersion
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.GalleryItemMetadata
import com.shifthackz.aisdv1.domain.usecase.caching.GetLastResultFromCacheUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.DeleteGalleryItemUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.GetAllGalleryIdsUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.ToggleImageLikeUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.ToggleImageVisibilityUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.GetGenerationResultUseCase
import com.shifthackz.aisdv1.presentation.components.core.GenerationFormUpdateEvent
import com.shifthackz.aisdv1.presentation.gallery.mocks.mockAiGenerationResult
import com.shifthackz.aisdv1.core.navigation.router.GalleryDetailRouter
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test

/**
 * Checks the gallery detail lifecycle, bounded metadata, and actions through the production ViewModel.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GalleryDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchersProvider = object : DispatchersProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val ui: CoroutineDispatcher = testDispatcher
        override val immediate: CoroutineDispatcher = testDispatcher
    }
    private var buildType = BuildType.FULL
    private val buildInfoProvider = object : BuildInfoProvider {
        override val isDebug = true
        override val buildNumber = 1
        override val version = BuildVersion()
        override val type: BuildType
            get() = buildType
        override val platform: Platform = Platform.ANDROID
    }
    private val getGenerationResultUseCase = mockk<GetGenerationResultUseCase>()
    private val getAllGalleryIdsUseCase = mockk<GetAllGalleryIdsUseCase>()
    private val getLastResultFromCacheUseCase = mockk<GetLastResultFromCacheUseCase>()
    private val deleteGalleryItemUseCase = mockk<DeleteGalleryItemUseCase>()
    private val toggleImageVisibilityUseCase = mockk<ToggleImageVisibilityUseCase>()
    private val toggleImageLikeUseCase = mockk<ToggleImageLikeUseCase>()
    private val generationFormUpdateEvent = mockk<GenerationFormUpdateEvent>(relaxed = true)
    private val router = mockk<GalleryDetailRouter>(relaxed = true)
    private val galleryReads = mockk<GalleryReadGateway>()
    private val platformActions = mockk<GalleryDetailPlatformActions>()
    private val errors = mutableListOf<Throwable>()
    private var activeViewModel: GalleryDetailViewModel? = null

    @Before
    fun initialize() {
        coEvery { galleryReads.metadata(any()) } coAnswers {
            firstArg<List<Long>>().map {
                getGenerationResultUseCase(
                    it
                ).toGalleryMetadata()
            }
        }
        every { galleryReads.observeItem(any()) } returns emptyFlow()

        coEvery { getGenerationResultUseCase(any()) } answers {
            mockAiGenerationResult.copy(id = invocation.args.first() as Long)
        }
        coEvery { getAllGalleryIdsUseCase() } returns listOf(mockAiGenerationResult.id)
        coEvery { getLastResultFromCacheUseCase() } returns mockAiGenerationResult
        coEvery { platformActions.copyText(any()) } returns GalleryDetailActionResult.Done
        coEvery { platformActions.saveImage(any()) } returns GalleryDetailActionResult.Done
        coEvery { platformActions.shareImage(any()) } returns GalleryDetailActionResult.Done
        coEvery { platformActions.shareText(any()) } returns GalleryDetailActionResult.Done
    }

    @After
    fun close() {
        activeViewModel?.viewModelScope?.cancel()
    }

    @Test
    fun `given gallery detail, initialized, expected generation result loaded`() =
        runTest(testDispatcher) {
            // Given
            // initialize() makes mockAiGenerationResult available through the existing gallery read
            // gateway and configures report visibility.

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expectedContent = mockAiGenerationResult.toGalleryMetadata().toGalleryDetailContent(
                shouldShowReportButton = true,
            )
            // Then
            Assert.assertEquals(
                GalleryDetailState(
                    loading = false,
                    tabs = GalleryDetailTab.consume(mockAiGenerationResult.type),
                    selectedTab = GalleryDetailTab.IMAGE,
                    galleryItemIds = listOf(mockAiGenerationResult.id),
                    content = expectedContent,
                    pagerContents = listOf(expectedContent),
                ),
                viewModel.state.value,
            )

        }

    @Test
    fun `given gallery detail, initialized with gallery items, expected pager content buffer loaded`() =
        runTest(testDispatcher) {
            // Given

            val items = (1L..8L).map { id ->
                mockAiGenerationResult.copy(id = id)
            }
            coEvery { getAllGalleryIdsUseCase() } returns items.map(AiGenerationResult::id)
            // When
            val viewModel = createViewModel(itemId = 4L)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(2, viewModel.state.value.pagerContentStartIndex)
            Assert.assertEquals(3, viewModel.state.value.pagerCurrentIndex)
            Assert.assertEquals(
                listOf(3L, 4L, 5L),
                viewModel.state.value.pagerContents.map(GalleryDetailContent::id),
            )

        }

    @Test
    fun `given gallery detail, navigate to buffered page, expected current content and pager buffer updated`() =
        runTest(testDispatcher) {
            // Given

            val items = (1L..8L).map { id ->
                mockAiGenerationResult.copy(id = id)
            }
            coEvery { getAllGalleryIdsUseCase() } returns items.map(AiGenerationResult::id)
            // When
            val viewModel = createViewModel(itemId = 4L)
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.NavigateToPage(5))
            advanceUntilIdle()

            // Then
            Assert.assertEquals(6L, viewModel.state.value.content?.id)
            Assert.assertEquals(4, viewModel.state.value.pagerContentStartIndex)
            Assert.assertEquals(5, viewModel.state.value.pagerCurrentIndex)
            Assert.assertEquals(
                listOf(5L, 6L, 7L),
                viewModel.state.value.pagerContents.map(GalleryDetailContent::id),
            )

        }

    @Test
    fun `given gallery detail, copy intent, expected platform clipboard action called`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryDetailIntent.CopyToClipboard("prompt"))
            advanceUntilIdle()

            // Then
            coVerify { platformActions.copyText("prompt") }

        }

    @Test
    fun `given gallery detail, delete request, expected delete dialog shown`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryDetailIntent.Delete.Request)

            // Then
            Assert.assertEquals(GalleryDetailDialog.DeleteConfirm, viewModel.state.value.dialog)

        }

    @Test
    fun `given gallery detail, delete confirmed, expected item deleted and back navigation called`() =
        runTest(testDispatcher) {
            // Given

            coEvery { deleteGalleryItemUseCase(ITEM_ID) } returns Unit
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.Delete.Confirm)
            advanceUntilIdle()

            // Then
            coVerify { deleteGalleryItemUseCase(ITEM_ID) }
            verify { router.navigateBack() }
            Assert.assertEquals(GalleryDetailDialog.None, viewModel.state.value.dialog)

        }

    @Test
    fun `given gallery detail, delete confirmed with neighbour item, expected neighbour opened`() =
        runTest(testDispatcher) {
            // Given

            val items = (1L..3L).map { id ->
                mockAiGenerationResult.copy(id = id)
            }
            coEvery { getAllGalleryIdsUseCase() } returns items.map(AiGenerationResult::id)
            coEvery { deleteGalleryItemUseCase(2L) } returns Unit
            // When
            val viewModel = createViewModel(itemId = 2L)
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.Delete.Confirm)

            // Then
            Assert.assertEquals(3L, viewModel.state.value.content?.id)
            Assert.assertEquals(listOf(1L, 3L), viewModel.state.value.galleryItemIds)
            verify(exactly = 0) { router.navigateBack() }

            advanceUntilIdle()
            coVerify { deleteGalleryItemUseCase(2L) }

        }

    @Test
    fun `given gallery detail, image export on original tab, expected original image saved`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.SelectTab(GalleryDetailTab.ORIGINAL))
            // When
            viewModel.processIntent(GalleryDetailIntent.Export.Image)
            advanceUntilIdle()

            // Then
            coVerify { platformActions.saveImage(mockAiGenerationResult.inputImage) }

        }

    @Test
    fun `given gallery detail, params export, expected params text shared`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryDetailIntent.Export.Params)
            advanceUntilIdle()

            // Then
            coVerify {
                platformActions.shareText(
                    match { text ->
                        text.contains(mockAiGenerationResult.prompt) &&
                                text.contains(mockAiGenerationResult.negativePrompt)
                    },
                )
            }

        }

    @Test
    fun `given gallery detail, send to txt2img, expected form update and text to image navigation`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryDetailIntent.SendTo.Txt2Img)
            advanceUntilIdle()

            // Then
            verify {
                generationFormUpdateEvent.update(
                    generation = mockAiGenerationResult,
                    route = AiGenerationResult.Type.TEXT_TO_IMAGE,
                    inputImage = false,
                )
            }
            verify { router.navigateToTextToImage() }

        }

    @Test
    fun `given gallery detail, send to img2img from original tab, expected form update and image to image navigation`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.SelectTab(GalleryDetailTab.ORIGINAL))
            // When
            viewModel.processIntent(GalleryDetailIntent.SendTo.Img2Img)
            advanceUntilIdle()

            // Then
            verify {
                generationFormUpdateEvent.update(
                    generation = mockAiGenerationResult,
                    route = AiGenerationResult.Type.IMAGE_TO_IMAGE,
                    inputImage = true,
                )
            }
            verify { router.navigateToImageToImage() }

        }

    @Test
    fun `given gallery detail, toggle visibility, expected hidden state updated`() =
        runTest(testDispatcher) {
            // Given

            coEvery { toggleImageVisibilityUseCase(ITEM_ID) } returns true
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.ToggleVisibility)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(true, viewModel.state.value.content?.hidden)

        }

    @Test
    fun `given gallery detail, toggle like, expected liked state updated`() =
        runTest(testDispatcher) {
            // Given

            coEvery { toggleImageLikeUseCase(ITEM_ID) } returns true
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryDetailIntent.ToggleLike)

            // Then
            Assert.assertEquals(true, viewModel.state.value.content?.liked)

            advanceUntilIdle()

            Assert.assertEquals(true, viewModel.state.value.content?.liked)

        }

    @Test
    fun `given gallery item, liking fails to persist, expected optimistic like rolled back with an error`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            coEvery { toggleImageLikeUseCase(ITEM_ID) } throws IllegalStateException("Like write failed")

            // When
            viewModel.processIntent(GalleryDetailIntent.ToggleLike)
            val optimisticState = viewModel.state.value
            advanceUntilIdle()

            // Then
            Assert.assertEquals(true, optimisticState.content?.liked)
            Assert.assertEquals(false, viewModel.state.value.content?.liked)
            Assert.assertEquals(false, viewModel.state.value.pagerContents.single().liked)
            Assert.assertEquals(
                GalleryDetailDialog.Error("Like write failed"),
                viewModel.state.value.dialog
            )
        }

    @Test
    fun `given visible gallery item, visibility write fails, expected its visibility restored in detail and pager`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            coEvery { toggleImageVisibilityUseCase(ITEM_ID) } throws IllegalStateException("Visibility write failed")

            // When
            viewModel.processIntent(GalleryDetailIntent.ToggleVisibility)
            val optimisticState = viewModel.state.value
            advanceUntilIdle()

            // Then
            Assert.assertEquals(true, optimisticState.content?.hidden)
            Assert.assertEquals(false, viewModel.state.value.content?.hidden)
            Assert.assertEquals(false, viewModel.state.value.pagerContents.single().hidden)
            Assert.assertEquals(
                GalleryDetailDialog.Error("Visibility write failed"),
                viewModel.state.value.dialog
            )
        }

    @Test
    fun `given shared gallery image, platform share fails, expected feedback with current image retained`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            val content = viewModel.state.value.content
            coEvery { platformActions.shareImage(any()) } returns GalleryDetailActionResult.Failed("Share failed")

            // When
            viewModel.processIntent(GalleryDetailIntent.Share.Image)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { platformActions.shareImage(mockAiGenerationResult.image) }
            Assert.assertEquals(content, viewModel.state.value.content)
            Assert.assertEquals(
                GalleryDetailDialog.Error("Share failed"),
                viewModel.state.value.dialog
            )
        }

    @Test
    fun `given first and last gallery items, pager moves past boundaries, expected selection clamped to existing items`() =
        runTest(testDispatcher) {
            // Given
            val nextId = ITEM_ID + 1
            coEvery { getAllGalleryIdsUseCase() } returns listOf(ITEM_ID, nextId)
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryDetailIntent.NavigatePrevious)
            advanceUntilIdle()
            val firstContent = viewModel.state.value.content
            viewModel.processIntent(GalleryDetailIntent.NavigateNext)
            advanceUntilIdle()
            viewModel.processIntent(GalleryDetailIntent.NavigateNext)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(ITEM_ID, firstContent?.id)
            Assert.assertEquals(nextId, viewModel.state.value.content?.id)
            Assert.assertEquals(1, viewModel.state.value.pagerCurrentIndex)
        }

    @Test
    fun `given a transient cached result is opened in the FOSS build, detail loads, expected one cached page without reporting action`() =
        runTest(testDispatcher) {
            // Given
            buildType = BuildType.FOSS
            val cached = mockAiGenerationResult.copy(id = 0)
            coEvery { getLastResultFromCacheUseCase() } returns cached

            // When
            val model = createViewModel(itemId = 0)
            advanceUntilIdle()

            // Then
            val content = checkNotNull(model.state.value.content)
            Assert.assertEquals(cached.image, content.imageBase64)
            Assert.assertFalse(content.showReportButton)
            Assert.assertEquals(listOf(content), model.state.value.pagerContents)
            coVerify(exactly = 0) { getAllGalleryIdsUseCase() }
            coVerify(exactly = 1) { getLastResultFromCacheUseCase() }
        }

    @Test
    fun `given detail metadata is missing from current stored order, a direct image route opens, expected isolated page retains its identity`() =
        runTest(testDispatcher) {
            // Given
            coEvery { getAllGalleryIdsUseCase() } returns listOf(17L, 19L)

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertEquals(listOf(ITEM_ID), model.state.value.galleryItemIds)
            Assert.assertEquals(ITEM_ID, model.state.value.content?.id)
            Assert.assertEquals(0, model.state.value.pagerCurrentIndex)
            Assert.assertEquals(1, model.state.value.pagerContents.size)
        }

    @Test
    fun `given a saved image detail has no database metadata, route initialization fails, expected loading ends with error`() =
        runTest(testDispatcher) {
            // Given
            val failure = IllegalStateException()
            coEvery { galleryReads.metadata(listOf(ITEM_ID)) } throws failure

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertFalse(model.state.value.loading)
            Assert.assertNull(model.state.value.content)
            Assert.assertEquals(
                GalleryDetailDialog.Error(Localization.string("error_generic")),
                model.state.value.dialog
            )
            Assert.assertEquals(listOf<Throwable>(failure), errors)
        }

    @Test
    fun `given the original image tab is selected, Share is pressed, expected input image sent and metadata retained`() =
        runTest(testDispatcher) {
            // Given
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(GalleryDetailIntent.SelectTab(GalleryDetailTab.ORIGINAL))
            val content = model.state.value.content

            // When
            model.processIntent(GalleryDetailIntent.Share.Image)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { platformActions.shareImage(mockAiGenerationResult.inputImage) }
            Assert.assertEquals(content, model.state.value.content)
            Assert.assertEquals(GalleryDetailDialog.None, model.state.value.dialog)
        }

    @Test
    fun `given a platform cannot save the gallery image, export is requested, expected visible fallback error that can be dismissed`() =
        runTest(testDispatcher) {
            // Given
            val model = createViewModel()
            advanceUntilIdle()
            coEvery { platformActions.saveImage(any()) } returns GalleryDetailActionResult.Unsupported

            // When
            model.processIntent(GalleryDetailIntent.Export.Image)
            advanceUntilIdle()
            val activeDialog = model.state.value.dialog
            model.processIntent(GalleryDetailIntent.DismissDialog)

            // Then
            coVerify(exactly = 1) { platformActions.saveImage(mockAiGenerationResult.image) }
            Assert.assertEquals(
                GalleryDetailDialog.Error(Localization.string("error_generic")),
                activeDialog
            )
            Assert.assertEquals(GalleryDetailDialog.None, model.state.value.dialog)
        }

    @Test
    fun `given the last gallery image cannot be deleted, delete is confirmed, expected current image retained and error offered`() =
        runTest(testDispatcher) {
            // Given
            val model = createViewModel()
            advanceUntilIdle()
            val failure = IllegalStateException("Image currently in use")
            coEvery { deleteGalleryItemUseCase(ITEM_ID) } throws failure

            // When
            model.processIntent(GalleryDetailIntent.Delete.Confirm)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(ITEM_ID, model.state.value.content?.id)
            Assert.assertEquals(
                GalleryDetailDialog.Error(checkNotNull(failure.message)),
                model.state.value.dialog
            )
            verify(exactly = 0) { router.navigateBack() }
        }

    @Test
    fun `given gallery detail is visible, external metadata flags and revision change, expected current and buffered page updated together`() =
        runTest(testDispatcher) {
            // Given
            val changes = MutableSharedFlow<GalleryItemMetadata?>()
            every { galleryReads.observeItem(ITEM_ID) } returns changes
            val model = createViewModel()
            advanceUntilIdle()
            val updated = mockAiGenerationResult.toGalleryMetadata().copy(
                imageRevision = "revision-after-edit",
                isHidden = true,
                isLiked = true,
            )

            // When
            changes.emit(updated)
            advanceUntilIdle()

            // Then
            val current = checkNotNull(model.state.value.content)
            Assert.assertEquals(updated.imageRevision, current.imageRevision)
            Assert.assertTrue(current.hidden)
            Assert.assertTrue(current.liked)
            Assert.assertEquals(current, model.state.value.pagerContents.single())
        }

    @Test
    fun `given the active detail image is deleted elsewhere, metadata observer receives removal, expected navigation out of detail`() =
        runTest(testDispatcher) {
            // Given
            val changes = MutableSharedFlow<GalleryItemMetadata?>()
            every { galleryReads.observeItem(ITEM_ID) } returns changes
            createViewModel()
            advanceUntilIdle()

            // When
            changes.emit(null)
            advanceUntilIdle()

            // Then
            verify(exactly = 1) { router.navigateBack() }
            coVerify(exactly = 0) { deleteGalleryItemUseCase(any()) }
        }

    @Test
    fun `given neighboring metadata fails to prefetch, the current image opens, expected current page usable and failure reported`() =
        runTest(testDispatcher) {
            // Given
            val neighbor = ITEM_ID + 1
            val failure = IllegalStateException("Adjacent image metadata unavailable")
            coEvery { getAllGalleryIdsUseCase() } returns listOf(ITEM_ID, neighbor)
            coEvery { galleryReads.metadata(listOf(ITEM_ID, neighbor)) } throws failure

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertEquals(ITEM_ID, model.state.value.content?.id)
            Assert.assertEquals(listOf(ITEM_ID), model.state.value.pagerContents.map { it.id })
            Assert.assertEquals(GalleryDetailDialog.None, model.state.value.dialog)
            Assert.assertEquals(listOf<Throwable>(failure), errors)
        }

    /**
     * Opens a detail route using production metadata mapping and a bounded pager cache.
     *
     * @param itemId Gallery identity, or zero for an unsaved cache result.
     * @param pagerBuffer Number of neighboring items retained on each side.
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(
        itemId: Long = ITEM_ID,
        pagerBuffer: Int = GALLERY_DETAIL_PAGER_BUFFER,
    ) = GalleryDetailViewModel(
        galleryReads = galleryReads,
        contentCache = BoundedGalleryDetailContentCache(mockGalleryMemoryBudget),
        diagnostics = mockk(relaxed = true),
        itemId = itemId,
        dispatchersProvider = dispatchersProvider,
        buildInfoProvider = buildInfoProvider,
        getGenerationResultUseCase = getGenerationResultUseCase,
        getAllGalleryIdsUseCase = getAllGalleryIdsUseCase,
        getLastResultFromCacheUseCase = getLastResultFromCacheUseCase,
        deleteGalleryItemUseCase = deleteGalleryItemUseCase,
        toggleImageVisibilityUseCase = toggleImageVisibilityUseCase,
        toggleImageLikeUseCase = toggleImageLikeUseCase,
        generationFormUpdateEvent = generationFormUpdateEvent,
        router = router,
        platformActions = platformActions,
        pagerBuffer = pagerBuffer,
        onError = errors::add,
    ).also { activeViewModel = it }

    private companion object {
        const val ITEM_ID = 5598L
    }
}
