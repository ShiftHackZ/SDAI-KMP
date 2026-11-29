package com.shifthackz.aisdv1.presentation.gallery.list

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.MediaStoreInfo
import com.shifthackz.aisdv1.presentation.gallery.preview.GalleryPreviewFixtures
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks gallery navigation, selection, and confirmation through the production grid and controls.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h1050dp")
class GalleryScreenInteractionTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<GalleryIntent>()
    private val first = GalleryPreviewFixtures.items[0]
    private val second = GalleryPreviewFixtures.items[1]
    private val grid = GalleryPreviewFixtures.grid.copy(
        items = listOf(first, second),
        itemIds = listOf(first.id, second.id)
    )

    @Test
    fun `given the regular gallery grid, the second image is tapped, expected the current viewport and exact image identity delivered`() {
        // Given
        render(grid)

        // When
        compose.onNodeWithText(imageLabel(second.id)).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    GalleryIntent.Viewport(0),
                    GalleryIntent.OpenItem(second.id)
                ), events
            )
        }
    }

    @Test
    fun `given the regular gallery grid, one image is long pressed, expected selection mode entered and that image toggled`() {
        // Given
        render(grid)

        // When
        compose.onNodeWithText(imageLabel(first.id)).performTouchInput { longClick() }

        // Then
        assertEvents(
            GalleryIntent.ChangeSelectionMode(true),
            GalleryIntent.ToggleItemSelection(first.id)
        )
    }

    @Test
    fun `given gallery selection mode has one image, another image is tapped, expected its selection toggled without opening details`() {
        // Given
        render(grid.copy(selectionMode = true, selection = listOf(first.id)))

        // When
        compose.onNodeWithText(imageLabel(second.id)).performClick()

        // Then
        assertEvents(GalleryIntent.ToggleItemSelection(second.id))
    }

    @Test
    fun `given selected images include a visible unliked result, group actions pressed, expected like hide export and delete requests`() {
        // Given
        val selected = grid.copy(
            selectionMode = true,
            selection = listOf(first.id),
            selectedFlags = listOf(first)
        )
        render(selected)

        // When
        compose.onNodeWithContentDescription(Localization.string("gallery_action_like"))
            .performClick()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_blur"))
            .performClick()
        compose.onNodeWithContentDescription(Localization.string("action_export")).performClick()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_delete"))
            .performClick()

        // Then
        assertEvents(
            GalleryIntent.ToggleSelectionLike,
            GalleryIntent.ToggleSelectionVisibility,
            GalleryIntent.Export.Selection.Request,
            GalleryIntent.Delete.Selection.Request,
        )
    }

    @Test
    fun `given gallery selection is active but empty, Cancel is pressed, expected selection mode closes`() {
        // Given
        render(grid.copy(selectionMode = true))

        // When
        compose.onNodeWithText(Localization.string("cancel"), ignoreCase = true).performClick()

        // Then
        assertEvents(GalleryIntent.ChangeSelectionMode(false))
    }

    @Test
    fun `given media exports are available below the gallery, Browse is pressed, expected folder request issued`() {
        // Given
        val media = MediaStoreInfo(count = 3, folderUri = "content://gallery/media")
        render(grid.copy(mediaStoreInfo = media))

        // When
        compose.onNodeWithText(Localization.string("browse"), ignoreCase = true).performClick()

        // Then
        compose.onNodeWithText(Localization.string("gallery_media_store_banner", "3"))
            .assertIsDisplayed()
        assertEvents(GalleryIntent.OpenMediaStoreFolder)
    }

    @Test
    fun `given the gallery menu is open with a media folder, Browse is selected, expected menu closes before folder request`() {
        // Given
        val media = MediaStoreInfo(count = 3, folderUri = "content://gallery/media")
        render(grid.copy(dropdownMenuShow = true, mediaStoreInfo = media))

        // When
        compose.onNodeWithText(Localization.string("browse")).performClick()

        // Then
        assertEvents(GalleryIntent.Dropdown.Close, GalleryIntent.OpenMediaStoreFolder)
    }

    @Test
    fun `given gallery shows confirmation for the selected images, Export is pressed, expected only selection export confirmed`() {
        // Given
        render(grid.copy(dialog = GalleryDialog.ConfirmExport(exportAll = false)))

        // When
        compose.onNodeWithText(Localization.string("action_export")).performClick()

        // Then
        assertEvents(GalleryIntent.Export.Selection.Confirm)
    }

    @Test
    fun `given gallery shows confirmation for full export, Export is pressed, expected full export confirmed`() {
        // Given
        render(grid.copy(dialog = GalleryDialog.ConfirmExport(exportAll = true)))

        // When
        compose.onNodeWithText(Localization.string("action_export")).performClick()

        // Then
        assertEvents(GalleryIntent.Export.All.Confirm)
    }

    @Test
    fun `given gallery shows confirmation for selected image deletion, Yes is pressed, expected only selected items confirmed for removal`() {
        // Given
        render(grid.copy(dialog = GalleryDialog.DeleteSelectionConfirm))

        // When
        compose.onNodeWithText(Localization.string("yes")).performClick()

        // Then
        assertEvents(GalleryIntent.Delete.Selection.Confirm)
    }

    @Test
    fun `given every selected image is already liked and hidden, group actions are pressed, expected unlike and reveal requests`() {
        // Given
        val item = first.copy(liked = true, hidden = true)
        val selected = grid.copy(
            selectionMode = true,
            selection = listOf(item.id),
            selectedFlags = listOf(item),
        )

        // When
        render(selected)
        compose.onNodeWithContentDescription(Localization.string("gallery_action_unlike"))
            .performClick()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_blur"))
            .performClick()

        // Then
        assertEvents(GalleryIntent.ToggleSelectionLike, GalleryIntent.ToggleSelectionVisibility)
    }

    @Test
    fun `given two gallery items are selected, Unselect all is pressed, expected only the current selection cleared`() {
        // Given
        val selected = grid.copy(selectionMode = true, selection = listOf(first.id, second.id))

        // When
        render(selected)
        compose.onNodeWithText(Localization.string("gallery_menu_unselect_all"), ignoreCase = true)
            .performClick()

        // Then
        compose.onNodeWithText(Localization.string("gallery_menu_selected", "2"))
            .assertIsDisplayed()
        assertEvents(GalleryIntent.UnselectAll)
    }

    @Test
    fun `given gallery can remove all items, the user confirms removal, expected the separate full deletion intent`() {
        // Given
        val state = grid.copy(dialog = GalleryDialog.DeleteAllConfirm)

        // When
        render(state)
        compose.onNodeWithText(Localization.string("yes")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("interaction_delete_all_sub_title"))
            .assertIsDisplayed()
        assertEvents(GalleryIntent.Delete.All.Confirm)
    }

    @Test
    fun `given gallery asks to remove every image, the user declines, expected dismissal without deletion`() {
        // Given
        val state = grid.copy(dialog = GalleryDialog.DeleteAllConfirm)

        // When
        render(state)
        compose.onNodeWithText(Localization.string("no")).performClick()

        // Then
        assertEvents(GalleryIntent.DismissDialog)
    }

    @Test
    fun `given the gallery is building an export archive, the dialog renders, expected progress without an additional export action`() {
        // Given
        val state = grid.copy(dialog = GalleryDialog.ExportInProgress)

        // When
        render(state)

        // Then
        compose.onNodeWithText(Localization.string("exporting_progress_title")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("exporting_progress_sub_title"))
            .assertIsDisplayed()
        compose.onNodeWithText(Localization.string("action_export")).assertDoesNotExist()
        assertEvents()
    }

    @Test
    fun `given exporting gallery images fails, the user acknowledges feedback, expected the operation message and dismissal only`() {
        // Given
        val message = "Gallery export failed"
        val state = grid.copy(dialog = GalleryDialog.Error(message))

        // When
        render(state)
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        compose.onNodeWithText(message).assertIsDisplayed()
        assertEvents(GalleryIntent.DismissDialog)
    }

    /**
     * Names the grid cell representing each persisted gallery image.
     *
     * @param id Identity supplied by the production grid.
     * @author Dmitriy Moroz
     */
    private fun imageLabel(id: Long) = "Gallery image $id"

    /**
     * Drives the actual gallery with the test's photo labels and no background widget.
     *
     * @param state Gallery ordering and user selection being exercised.
     * @author Dmitriy Moroz
     */
    private fun render(state: GalleryState) {
        compose.setContent {
            MaterialTheme {
                GalleryScreenContent(
                    state = state,
                    processIntent = { events.add(it) },
                    backgroundWorkContent = {},
                    imageContent = { image, _ -> Text(imageLabel(image.id)) },
                )
            }
        }
    }

    /**
     * Compares user actions independently of the grid's initial viewport emission.
     *
     * @param expected Intents emitted in response to the user's action.
     * @author Dmitriy Moroz
     */
    private fun assertEvents(vararg expected: GalleryIntent) {
        compose.runOnIdle {
            assertEquals(
                expected.toList(),
                events.filterNot { it is GalleryIntent.Viewport })
        }
    }
}
