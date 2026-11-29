package com.shifthackz.aisdv1.presentation.gallery.detail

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
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchersProvider = object : DispatchersProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val ui: CoroutineDispatcher = testDispatcher
        override val immediate: CoroutineDispatcher = testDispatcher
    }
    private val buildInfoProvider = object : BuildInfoProvider {
        override val isDebug = true
        override val buildNumber = 1
        override val version = BuildVersion()
        override val type = BuildType.FULL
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
    )

    private companion object {
        const val ITEM_ID = 5598L
    }
}
