package com.shifthackz.aisdv1.presentation.settings.modal

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.Grid
import com.shifthackz.aisdv1.domain.entity.NetworkTimeout
import com.shifthackz.aisdv1.presentation.components.modal.grid.densityLabel
import com.shifthackz.aisdv1.presentation.settings.SettingsIntent
import com.shifthackz.aisdv1.presentation.settings.SettingsModal
import com.shifthackz.aisdv1.presentation.settings.label
import com.shifthackz.aisdv1.presentation.settings.platform.SettingsPlatformActions
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the Settings picker and confirmation callbacks through their production surfaces.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h1050dp")
class SettingsModalRendererTest {
    @get:Rule
    val compose = createComposeRule()

    private val platform = mockk<SettingsPlatformActions>(relaxUnitFun = true)
    private val events = mutableListOf<SettingsIntent>()

    @Test
    fun `given Clear cache confirmation is shown, No is pressed, expected dismissal only`() {
        // Given
        render(SettingsModal.ClearAppCache)

        // When
        compose.onNodeWithText(Localization.string("no")).performClick()

        // Then
        assertEvents(SettingsIntent.DismissDialog)
    }

    @Test
    fun `given Clear cache confirmation is shown, Yes is pressed, expected cache cleanup requested`() {
        // Given
        render(SettingsModal.ClearAppCache)

        // When
        compose.onNodeWithText(Localization.string("yes")).performClick()

        // Then
        assertEvents(SettingsIntent.Action.ClearAppCache.Confirm)
    }

    @Test
    fun `given a model chooser holds the selected remote model, Select is pressed, expected confirmed checkpoint sent`() {
        // Given
        val model = "Selected checkpoint"
        render(SettingsModal.SelectSdModel(listOf(model, "Alternate checkpoint"), model))

        // When
        compose.onNodeWithText(Localization.string("action_select")).performClick()

        // Then
        assertEvents(SettingsIntent.SdModel.Select(model))
    }

    @Test
    fun `given the connection timeout has an Android limit, a different duration is chosen, expected only connection timeout changed`() {
        // Given
        val saved = NetworkTimeout.TWO_MINUTES
        val replacement = NetworkTimeout.FIVE_MINUTES
        render(SettingsModal.ConnectionTimeout(saved, supported = true))
        compose.onNodeWithText(saved.label()).assertIsSelected()

        // When
        compose.onNodeWithText(replacement.label()).performClick()

        // Then
        compose.onNodeWithText(Localization.string("settings_connection_timeout_description"))
            .assertIsDisplayed()
        assertEvents(SettingsIntent.SetConnectionTimeout(replacement))
    }

    @Test
    fun `given the generation timeout is finite, Unlimited is selected, expected only generation timeout changed`() {
        // Given
        render(SettingsModal.GenerationTimeout(NetworkTimeout.TEN_MINUTES))

        // When
        compose.onNodeWithText(NetworkTimeout.NO_LIMIT.label()).performClick()

        // Then
        assertEvents(SettingsIntent.SetGenerationTimeout(NetworkTimeout.NO_LIMIT))
    }

    @Test
    fun `given gallery density is set to two columns, four columns are chosen, expected density saved then picker dismissed`() {
        // Given
        render(SettingsModal.GalleryGrid(Grid.Fixed2))

        // When
        compose.onNodeWithText(Grid.Fixed4.densityLabel()).performClick()

        // Then
        assertEvents(
            SettingsIntent.Action.GalleryGrid.Set(Grid.Fixed4),
            SettingsIntent.DismissDialog
        )
    }

    @Test
    fun `given media save requires manual permission, the Settings message is acknowledged, expected platform settings opened`() {
        // Given
        render(SettingsModal.ManualPermission(Localization.string("permission_storage")))

        // When
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        assertEvents(SettingsIntent.DismissDialog)
        verify(exactly = 1) { platform.openAppSettings() }
    }

    /**
     * Mounts one Settings modal with its platform and intent boundaries.
     *
     * @param modal Current chooser or confirmation state.
     * @author Dmitriy Moroz
     */
    private fun render(modal: SettingsModal) {
        compose.setContent {
            MaterialTheme {
                SettingsModalRenderer(modal, platform, processIntent = { events.add(it) })
            }
        }
    }

    /**
     * Verifies the ordered effects emitted by the modal's visible controls.
     *
     * @param expected Intents expected after interaction.
     * @author Dmitriy Moroz
     */
    private fun assertEvents(vararg expected: SettingsIntent) {
        compose.runOnIdle { assertEquals(expected.toList(), events) }
    }
}
