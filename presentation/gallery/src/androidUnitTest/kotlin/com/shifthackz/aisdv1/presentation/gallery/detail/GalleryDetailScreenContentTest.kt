package com.shifthackz.aisdv1.presentation.gallery.detail

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.presentation.components.widget.image.GalleryImageLoader
import com.shifthackz.aisdv1.presentation.gallery.preview.GalleryPreviewFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises gallery detail selection, image identity, and accessible actions through the screen.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h1050dp")
class GalleryDetailScreenContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val loader = mockk<GalleryImageLoader>()
    private val state = mutableStateOf(GalleryPreviewFixtures.detailState())
    private val events = mutableListOf<GalleryDetailIntent>()

    @Test
    fun `given saved image details, the image composition is measured, expected viewport-sized output loaded by revision`() {
        // Given
        val image = GalleryPreviewFixtures.detail
        coEvery { loader.load(image.id, image.imageRevision, false, any(), any()) } returns bitmap()

        // When
        render(loader)
        compose.waitForIdle()

        // Then
        coVerify(atLeast = 1) {
            loader.load(
                image.id,
                image.imageRevision,
                false,
                match { it >= 64 && it % 64 == 0 },
                any()
            )
        }
        coVerify(exactly = 0) { loader.loadTransient(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `given image to image details with a saved original, Original is chosen, expected input decoding at the same persisted identity`() {
        // Given
        val image = GalleryPreviewFixtures.detail.copy(
            generationType = AiGenerationResult.Type.IMAGE_TO_IMAGE,
            inputImageBase64 = GalleryPreviewFixtures.ImageBase64,
        )
        state.value = GalleryPreviewFixtures.detailState(image)
        coEvery { loader.load(image.id, image.imageRevision, any(), any(), any()) } returns bitmap()
        render(loader)

        // When
        compose.onNodeWithText(Localization.string("gallery_tab_original")).performClick()
        compose.runOnIdle {
            state.value = state.value.copy(selectedTab = GalleryDetailTab.ORIGINAL)
        }
        compose.waitForIdle()

        // Then
        assertEquals(listOf(GalleryDetailIntent.SelectTab(GalleryDetailTab.ORIGINAL)), events)
        coVerify(atLeast = 1) { loader.load(image.id, image.imageRevision, true, any(), any()) }
    }

    @Test
    fun `given an unsaved gallery result, its image opens in detail, expected original bytes loaded through the transient renderer`() {
        // Given
        val image = GalleryPreviewFixtures.detail.copy(
            id = 0,
            imageBase64 = GalleryPreviewFixtures.ImageBase64
        )
        state.value = GalleryPreviewFixtures.detailState(image)
        coEvery {
            loader.loadTransient(
                image.imageRevision,
                image.imageBase64,
                false,
                any(),
                any()
            )
        } returns null

        // When
        render(loader)
        compose.waitForIdle()

        // Then
        coVerify(atLeast = 1) {
            loader.loadTransient(
                image.imageRevision,
                image.imageBase64,
                false,
                any(),
                any()
            )
        }
        coVerify(exactly = 0) { loader.load(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `given a bounded gallery detail window, the current image is swiped, expected neighboring global page requested`() {
        // Given
        val image = GalleryPreviewFixtures.detail.copy(id = 2, imageRevision = "revision-2")
        val next = image.copy(id = 3, imageRevision = "revision-3")
        state.value = GalleryPreviewFixtures.detailState(image).copy(
            galleryItemIds = listOf(1L, 2L, 3L),
            pagerContents = listOf(image, next),
            pagerContentStartIndex = 1,
            pagerCurrentIndex = 1,
        )
        coEvery { loader.load(any(), any(), false, any(), any()) } returns bitmap()
        render(loader)

        // When
        compose.onRoot().performTouchInput { swipeLeft() }

        // Then
        compose.runOnIdle { assertEquals(listOf(GalleryDetailIntent.NavigateToPage(2)), events) }
        coVerify(atLeast = 1) { loader.load(next.id, next.imageRevision, false, any(), any()) }
    }

    @Test
    fun `given visible gallery metadata, the provider value copy button is pressed, expected only the displayed provider copied`() {
        // Given
        val image = GalleryPreviewFixtures.detail
        val provider = checkNotNull(image.provider)
        state.value = GalleryPreviewFixtures.detailState(image, GalleryDetailTab.INFO)
        render()

        // When
        compose.onNode(
            hasContentDescription(Localization.string("action_copy")) and hasAnySibling(
                hasText(
                    provider
                )
            ),
            useUnmergedTree = false,
        ).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(GalleryDetailIntent.CopyToClipboard(provider)),
                events
            )
        }
    }

    @Test
    fun `given a liked image with reporting available, action buttons are selected, expected report and image actions forwarded`() {
        // Given
        state.value = GalleryPreviewFixtures.detailState(
            GalleryPreviewFixtures.detail.copy(liked = true, hidden = true, showReportButton = true)
        )
        render()

        // When
        compose.onNodeWithContentDescription(Localization.string("gallery_action_unlike"))
            .performClick()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_blur"))
            .performClick()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_report"))
            .performClick()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_delete"))
            .performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    GalleryDetailIntent.ToggleLike,
                    GalleryDetailIntent.ToggleVisibility,
                    GalleryDetailIntent.Report,
                    GalleryDetailIntent.Delete.Request,
                ),
                events,
            )
        }
    }

    @Test
    fun `given an existing gallery image is awaiting deletion confirmation, No is pressed, expected dismissal without deletion`() {
        // Given
        state.value = state.value.copy(dialog = GalleryDetailDialog.DeleteConfirm)
        render()
        compose.onNodeWithText(Localization.string("interaction_delete_generation_title"))
            .assertIsDisplayed()

        // When
        compose.onNodeWithText(Localization.string("no")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(GalleryDetailIntent.DismissDialog), events) }
    }

    /**
     * Decodes the same bundled PNG that supplies gallery preview input.
     *
     * @author Dmitriy Moroz
     */
    private fun bitmap(): ImageBitmap {
        val bytes = Base64.decode(GalleryPreviewFixtures.ImageBase64, Base64.DEFAULT)
        return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)).asImageBitmap()
    }

    /**
     * Mounts the production gallery detail surface with an optional controlled image source.
     *
     * @param imageLoader Boundary receiving requested gallery identity, revision, and image type.
     * @author Dmitriy Moroz
     */
    private fun render(imageLoader: GalleryImageLoader? = null) {
        compose.setContent {
            MaterialTheme {
                GalleryDetailScreenContent(
                    state = state.value,
                    imageLoader = imageLoader,
                    processIntent = { events.add(it) },
                )
            }
        }
    }
}
