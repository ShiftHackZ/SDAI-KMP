package com.shifthackz.aisdv1.presentation.gallery.list

import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import com.shifthackz.aisdv1.presentation.gallery.mocks.mockGalleryMemoryBudget
import com.shifthackz.aisdv1.presentation.gallery.mocks.mockAiGenerationResult
import com.shifthackz.aisdv1.presentation.gallery.mocks.toGalleryMetadata
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.AiGenerationResultPreview
import com.shifthackz.aisdv1.domain.entity.BackgroundWorkResult
import com.shifthackz.aisdv1.domain.entity.Grid
import com.shifthackz.aisdv1.domain.entity.MediaStoreInfo
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.gallery.DeleteAllGalleryUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.DeleteGalleryItemsUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.GetMediaStoreInfoUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.SetGalleryItemsLikedUseCase
import com.shifthackz.aisdv1.domain.usecase.gallery.SetGalleryItemsVisibilityUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveGenerationResultCountUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveGenerationResultPreviewPageUseCase
import com.shifthackz.aisdv1.core.navigation.router.GalleryRouter
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert
import org.junit.Before
import org.junit.Test


/**
 * Exercises gallery paging, selection and user-visible results of storage operations.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchersProvider = object : DispatchersProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val ui: CoroutineDispatcher = testDispatcher
        override val immediate: CoroutineDispatcher = testDispatcher
    }
    private val getMediaStoreInfoUseCase = mockk<GetMediaStoreInfoUseCase>()
    private val backgroundWorkObserver = mockk<BackgroundWorkObserver>()
    private val preferenceManager = mockk<PreferenceManager>()
    private val deleteAllGalleryUseCase = mockk<DeleteAllGalleryUseCase>()
    private val deleteGalleryItemsUseCase = mockk<DeleteGalleryItemsUseCase>()
    private val setGalleryItemsVisibilityUseCase = mockk<SetGalleryItemsVisibilityUseCase>()
    private val setGalleryItemsLikedUseCase = mockk<SetGalleryItemsLikedUseCase>()
    private val observeGenerationResultPreviewPageUseCase =
        mockk<ObserveGenerationResultPreviewPageUseCase>()
    private val observeGenerationResultCountUseCase = mockk<ObserveGenerationResultCountUseCase>()
    private val galleryExportService = mockk<GalleryExportService>()
    private val galleryReads = mockk<GalleryReadGateway>()
    private val galleryRouter = mockk<GalleryRouter>(relaxed = true)
    private val errors = mutableListOf<Throwable>()

    @Before
    fun initialize() {
        every { preferenceManager.galleryGrid } returns Grid.Fixed2
        every { preferenceManager.observe() } returns flowOf(Settings(galleryGrid = Grid.Fixed3))
        every { backgroundWorkObserver.observeResult() } returns emptyFlow()
        coEvery { getMediaStoreInfoUseCase() } returns MediaStoreInfo(
            count = 5,
            folderUri = "content://gallery",
        )
        every {
            observeGenerationResultPreviewPageUseCase(limit = PAGE_SIZE, offset = 0)
        } returns flowOf(listOf(generationResultPreview(id = 1L, hidden = false)))
        every { observeGenerationResultCountUseCase() } returns flowOf(5)
        every { galleryReads.observeIds() } answers { observeGenerationResultCountUseCase().map { (1L..it.toLong()).toList() } }
        every {
            galleryReads.observeMetadata(
                any(),
                any()
            )
        } answers {
            observeGenerationResultPreviewPageUseCase(
                PAGE_SIZE,
                0
            ).map { rows ->
                rows.map { row ->
                    mockAiGenerationResult.copy(
                        id = row.id,
                        hidden = row.hidden,
                        liked = row.liked
                    ).toGalleryMetadata()
                }
            }
        }
        coEvery { galleryReads.flags(any()) } coAnswers {
            val ids = firstArg<List<Long>>()
            observeGenerationResultPreviewPageUseCase(PAGE_SIZE, 0).first().filter { it.id in ids }
        }
    }

    @Test
    fun `given gallery, initialized, expected media store and first page loaded`() =
        runTest(testDispatcher) {
            // Given
            // initialize() provides five gallery IDs, the first visible item, content://gallery metadata,
            // and Grid.Fixed3 through existing stubs.

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertEquals(
                GalleryState(
                    loading = false,
                    items = listOf(
                        GalleryGridItemUi(id = 1L, hidden = false),
                    ),
                    itemIds = (1L..5L).toList(),
                    mediaStoreInfo = MediaStoreInfo(5, "content://gallery"),
                    grid = Grid.Fixed3,
                ),
                viewModel.state.value,
            )

        }

    @Test
    fun `given gallery, open item intent, expected gallery router called`() =
        runTest(testDispatcher) {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryIntent.OpenItem(1L))

            // Then
            verify { galleryRouter.navigateToGalleryDetails(1L) }

        }

    @Test
    fun `given gallery, export all confirmed, expected share export effect`() =
        runTest(testDispatcher) {
            // Given

            coEvery {
                galleryExportService.export(null)
            } returns GalleryExportResult("/tmp/gallery.zip")
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryIntent.Export.All.Confirm)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(
                GalleryEffect.ShareExport("/tmp/gallery.zip"),
                viewModel.effect.firstOrNull(),
            )
            coVerify { galleryExportService.export(null) }

        }

    @Test
    fun `given gallery, delete selection confirmed, expected selection cleared and gallery reloaded`() =
        runTest(testDispatcher) {
            // Given

            coEvery { deleteGalleryItemsUseCase(listOf(1L)) } returns Unit
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            viewModel.processIntent(GalleryIntent.Delete.Selection.Confirm)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.selectionMode)
            Assert.assertTrue(viewModel.state.value.selection.isEmpty())
            coVerify { deleteGalleryItemsUseCase(listOf(1L)) }
            coVerify(atLeast = 2) { getMediaStoreInfoUseCase() }

        }

    @Test
    fun `given gallery, visible selection visibility toggled, expected items hidden and selection cleared`() =
        runTest(testDispatcher) {
            // Given

            coEvery { setGalleryItemsVisibilityUseCase(listOf(1L), true) } returns Unit
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            viewModel.processIntent(GalleryIntent.ToggleSelectionVisibility)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.selectionMode)
            Assert.assertTrue(viewModel.state.value.selection.isEmpty())
            coVerify { setGalleryItemsVisibilityUseCase(listOf(1L), true) }
            coVerify(atLeast = 2) { getMediaStoreInfoUseCase() }

        }

    @Test
    fun `given gallery, hidden selection visibility toggled, expected items unhidden and selection cleared`() =
        runTest(testDispatcher) {
            // Given

            every {
                observeGenerationResultPreviewPageUseCase(limit = PAGE_SIZE, offset = 0)
            } returns flowOf(listOf(generationResultPreview(id = 1L, hidden = true)))
            coEvery { setGalleryItemsVisibilityUseCase(listOf(1L), false) } returns Unit
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            viewModel.processIntent(GalleryIntent.ToggleSelectionVisibility)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.selectionMode)
            Assert.assertTrue(viewModel.state.value.selection.isEmpty())
            coVerify { setGalleryItemsVisibilityUseCase(listOf(1L), false) }
            coVerify(atLeast = 2) { getMediaStoreInfoUseCase() }

        }

    @Test
    fun `given gallery, unliked selection like toggled, expected items liked and selection cleared`() =
        runTest(testDispatcher) {
            // Given

            coEvery { setGalleryItemsLikedUseCase(listOf(1L), true) } returns Unit
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            viewModel.processIntent(GalleryIntent.ToggleSelectionLike)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.selectionMode)
            Assert.assertTrue(viewModel.state.value.selection.isEmpty())
            coVerify { setGalleryItemsLikedUseCase(listOf(1L), true) }
            coVerify(atLeast = 2) { getMediaStoreInfoUseCase() }

        }

    @Test
    fun `given gallery, liked selection like toggled, expected items unliked and selection cleared`() =
        runTest(testDispatcher) {
            // Given

            every {
                observeGenerationResultPreviewPageUseCase(limit = PAGE_SIZE, offset = 0)
            } returns flowOf(listOf(generationResultPreview(id = 1L, hidden = false, liked = true)))
            coEvery { setGalleryItemsLikedUseCase(listOf(1L), false) } returns Unit
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            viewModel.processIntent(GalleryIntent.ToggleSelectionLike)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.selectionMode)
            Assert.assertTrue(viewModel.state.value.selection.isEmpty())
            coVerify { setGalleryItemsLikedUseCase(listOf(1L), false) }
            coVerify(atLeast = 2) { getMediaStoreInfoUseCase() }

        }

    @Test
    fun `given a large gallery, the user scrolls beyond the first window, expected bounded metadata replacement without losing IDs`() =
        runTest(testDispatcher) {
            // Given
            val orderedIds = (1L..600L).toList()
            every { galleryReads.observeIds() } returns flowOf(orderedIds)
            val firstVisibleIndex = 240
            val offset = firstVisibleIndex - mockGalleryMemoryBudget.metadataPrefetch
            val item =
                mockAiGenerationResult.copy(id = orderedIds[offset], imageRevision = "new-image")
            every {
                galleryReads.observeMetadata(
                    mockGalleryMemoryBudget.metadataWindow,
                    offset
                )
            } returns
                    flowOf(listOf(item.toGalleryMetadata()))
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryIntent.Viewport(firstVisibleIndex))
            advanceUntilIdle()

            // Then
            Assert.assertEquals(orderedIds, viewModel.state.value.itemIds)
            Assert.assertEquals(item.id, viewModel.state.value.items.single().id)
            Assert.assertEquals("new-image", viewModel.state.value.items.single().imageRevision)
            verify(exactly = 1) {
                galleryReads.observeMetadata(
                    mockGalleryMemoryBudget.metadataWindow,
                    offset
                )
            }
        }

    @Test
    fun `given two images are selected, one is externally removed, expected selection and flags reconciled to remaining item`() =
        runTest(testDispatcher) {
            // Given
            val ids = MutableStateFlow(listOf(1L, 2L))
            every { galleryReads.observeIds() } returns ids
            coEvery { galleryReads.flags(listOf(2L)) } returns
                    listOf(generationResultPreview(2L, hidden = true, liked = true))
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(2L))
            advanceUntilIdle()

            // When
            ids.value = listOf(2L)
            advanceUntilIdle()

            // Then
            val state = viewModel.state.value
            Assert.assertEquals(listOf(2L), state.itemIds)
            Assert.assertEquals(listOf(2L), state.selection)
            Assert.assertEquals(
                GalleryGridItemUi(2L, hidden = true, liked = true),
                state.selectedFlags.single()
            )
        }

    @Test
    fun `given loading selected flags is slow, the selection changes before the read returns, expected stale flags discarded`() =
        runTest(testDispatcher) {
            // Given
            val oldFlags = CompletableDeferred<List<AiGenerationResultPreview>>()
            coEvery { galleryReads.flags(listOf(1L)) } coAnswers { oldFlags.await() }
            coEvery { galleryReads.flags(listOf(1L, 2L)) } returns listOf(
                generationResultPreview(1L, hidden = false, liked = false),
                generationResultPreview(2L, hidden = false, liked = true),
            )
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            runCurrent()

            // When
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(2L))
            runCurrent()
            oldFlags.complete(listOf(generationResultPreview(1L, hidden = true)))
            runCurrent()

            // Then
            val state = viewModel.state.value
            Assert.assertEquals(listOf(1L, 2L), state.selection)
            Assert.assertEquals(listOf(1L, 2L), state.selectedFlags.map { it.id })
            Assert.assertFalse(state.selectedFlags.first().hidden)
            Assert.assertTrue(state.selectedFlags.last().liked)
        }

    @Test
    fun `given the gallery metadata store cannot be read, the gallery opens, expected loading cleared and error reported`() =
        runTest(testDispatcher) {
            // Given
            val failure = IOException("Metadata unavailable")
            every { galleryReads.observeMetadata(any(), any()) } returns flow { throw failure }

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.loading)
            Assert.assertEquals(
                GalleryDialog.Error(Localization.string("error_generic")),
                viewModel.state.value.dialog
            )
            Assert.assertTrue(errors.single() is IOException)
            Assert.assertEquals(failure.message, errors.single().message)
        }

    @Test
    fun `given a generated image completes in the background, the gallery receives success, expected updated media folder information`() =
        runTest(testDispatcher) {
            // Given
            val workResults = MutableStateFlow<BackgroundWorkResult>(BackgroundWorkResult.None)
            every { backgroundWorkObserver.observeResult() } returns workResults
            val viewModel = createViewModel()
            advanceUntilIdle()
            val expectedInfo = MediaStoreInfo(6, "content://gallery-updated")
            coEvery { getMediaStoreInfoUseCase() } returns expectedInfo

            // When
            workResults.value = BackgroundWorkResult.Success(listOf(mockAiGenerationResult))
            advanceUntilIdle()

            // Then
            Assert.assertEquals(expectedInfo, viewModel.state.value.mediaStoreInfo)
            coVerify(exactly = 2) { getMediaStoreInfoUseCase() }
        }

    @Test
    fun `given a subset of gallery items is selected, export is confirmed, expected archive contains only selected IDs`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            val selected = listOf(1L, 3L)
            val archive = GalleryExportResult("/tmp/gallery-selection.zip")
            coEvery { galleryExportService.export(selected) } returns archive
            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            selected.forEach { viewModel.processIntent(GalleryIntent.ToggleItemSelection(it)) }

            // When
            viewModel.processIntent(GalleryIntent.Export.Selection.Request)
            val confirmation = viewModel.state.value.dialog
            viewModel.processIntent(GalleryIntent.Export.Selection.Confirm)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(GalleryDialog.ConfirmExport(false), confirmation)
            coVerify(exactly = 1) { galleryExportService.export(selected) }
            coVerify(exactly = 0) { galleryExportService.export(null) }
            Assert.assertEquals(
                GalleryEffect.ShareExport(archive.filePath),
                withTimeout(1_000) { viewModel.effect.first() })
            Assert.assertEquals(GalleryDialog.None, viewModel.state.value.dialog)
        }

    @Test
    fun `given export of a selected image fails, archive creation returns an error, expected selection retained and progress dismissed`() =
        runTest(testDispatcher) {
            // Given
            val instance = createViewModel()
            advanceUntilIdle()
            val selected = listOf(1L)
            val failure = IOException("Archive destination unavailable")
            coEvery { galleryExportService.export(selected) } throws failure
            instance.processIntent(GalleryIntent.ChangeSelectionMode(true))
            instance.processIntent(GalleryIntent.ToggleItemSelection(1L))

            // When
            instance.processIntent(GalleryIntent.Export.Selection.Confirm)
            val inProgress = instance.state.value.dialog
            advanceUntilIdle()

            // Then
            Assert.assertEquals(GalleryDialog.ExportInProgress, inProgress)
            Assert.assertEquals(
                GalleryDialog.Error("Archive destination unavailable"),
                instance.state.value.dialog
            )
            Assert.assertEquals(selected, instance.state.value.selection)
            Assert.assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given full gallery deletion is requested, confirmation is dismissed and then accepted, expected only confirmed deletion executed`() =
        runTest(testDispatcher) {
            // Given
            coEvery { deleteAllGalleryUseCase() } returns Unit
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryIntent.Delete.All.Request)
            val confirming = viewModel.state.value.dialog
            viewModel.processIntent(GalleryIntent.DismissDialog)
            val dismissed = viewModel.state.value.dialog
            coVerify(exactly = 0) { deleteAllGalleryUseCase() }
            viewModel.processIntent(GalleryIntent.Delete.All.Request)
            viewModel.processIntent(GalleryIntent.Delete.All.Confirm)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(GalleryDialog.DeleteAllConfirm, confirming)
            Assert.assertEquals(GalleryDialog.None, dismissed)
            coVerify(exactly = 1) { deleteAllGalleryUseCase() }
            coVerify(exactly = 2) { getMediaStoreInfoUseCase() }
        }

    @Test
    fun `given selection cannot be deleted, confirmed removal fails, expected items remain selected with a visible error`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            val failure = IOException("Gallery is read-only")
            coEvery { deleteGalleryItemsUseCase(listOf(1L)) } throws failure
            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))

            // When
            viewModel.processIntent(GalleryIntent.Delete.Selection.Request)
            val confirmation = viewModel.state.value.dialog
            viewModel.processIntent(GalleryIntent.Delete.Selection.Confirm)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(GalleryDialog.DeleteSelectionConfirm, confirmation)
            Assert.assertEquals(
                GalleryDialog.Error("Gallery is read-only"),
                viewModel.state.value.dialog
            )
            Assert.assertTrue(viewModel.state.value.selectionMode)
            Assert.assertEquals(listOf(1L), viewModel.state.value.selection)
            Assert.assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given visibility persistence fails without a message, the selected image is hidden, expected localized generic error and unchanged selection`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            val failure = IOException()
            coEvery { setGalleryItemsVisibilityUseCase(listOf(1L), true) } throws failure
            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryIntent.ToggleSelectionVisibility)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(
                GalleryDialog.Error(Localization.string("error_generic")),
                viewModel.state.value.dialog
            )
            Assert.assertEquals(listOf(1L), viewModel.state.value.selection)
            Assert.assertFalse(viewModel.state.value.selectedFlags.single().hidden)
            Assert.assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given liking selected images fails, the favorite action completes, expected selection retained for retry`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()
            val failure = IOException("Write failed")
            coEvery { setGalleryItemsLikedUseCase(listOf(1L), true) } throws failure
            viewModel.processIntent(GalleryIntent.ChangeSelectionMode(true))
            viewModel.processIntent(GalleryIntent.ToggleItemSelection(1L))
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryIntent.ToggleSelectionLike)
            advanceUntilIdle()

            // Then
            Assert.assertEquals(GalleryDialog.Error("Write failed"), viewModel.state.value.dialog)
            Assert.assertEquals(listOf(1L), viewModel.state.value.selection)
            Assert.assertFalse(viewModel.state.value.selectedFlags.single().liked)
            Assert.assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given gallery has a media folder, opening it is requested from the dropdown, expected persisted folder URI emitted`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(GalleryIntent.Dropdown.Show)
            val menuWasOpen = viewModel.state.value.dropdownMenuShow
            viewModel.processIntent(GalleryIntent.Dropdown.Close)
            viewModel.processIntent(GalleryIntent.OpenMediaStoreFolder)
            val effect = withTimeout(1_000) { viewModel.effect.first() }

            // Then
            Assert.assertTrue(menuWasOpen)
            Assert.assertFalse(viewModel.state.value.dropdownMenuShow)
            Assert.assertEquals(GalleryEffect.OpenMediaStoreFolder("content://gallery"), effect)
        }

    /**
     * Opens the production gallery ViewModel using the fixture's memory budget and coroutine dispatcher.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel() = GalleryViewModel(
        galleryReads = galleryReads,
        memoryBudget = mockGalleryMemoryBudget,
        diagnostics = mockk(relaxed = true),
        dispatchersProvider = dispatchersProvider,
        getMediaStoreInfoUseCase = getMediaStoreInfoUseCase,
        backgroundWorkObserver = backgroundWorkObserver,
        preferenceManager = preferenceManager,
        deleteAllGalleryUseCase = deleteAllGalleryUseCase,
        deleteGalleryItemsUseCase = deleteGalleryItemsUseCase,
        setGalleryItemsVisibilityUseCase = setGalleryItemsVisibilityUseCase,
        setGalleryItemsLikedUseCase = setGalleryItemsLikedUseCase,
        galleryExportService = galleryExportService,
        galleryRouter = galleryRouter,
        onError = { errors.add(it) },
    )

    private fun generationResultPreview(id: Long, hidden: Boolean, liked: Boolean = false) =
        AiGenerationResultPreview(
            id = id,
            hidden = hidden,
            liked = liked,
        )

    private companion object {
        const val PAGE_SIZE = 30
    }
}
