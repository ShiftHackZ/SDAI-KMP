package com.shifthackz.aisdv1.presentation.backup.dialog

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.backup.BackupCategory
import com.shifthackz.aisdv1.domain.entity.backup.BackupProgress
import com.shifthackz.aisdv1.domain.entity.backup.BackupRestoreNotice
import com.shifthackz.aisdv1.domain.entity.backup.BackupRestoreResult
import com.shifthackz.aisdv1.presentation.backup.BackupIntent
import com.shifthackz.aisdv1.presentation.backup.BackupState
import com.shifthackz.aisdv1.presentation.backup.component.providerName
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies backup feedback and action routing through the real dialog content.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class BackupDialogsTest {
    @get:Rule
    val compose = createComposeRule()

    private val intents = mutableListOf<BackupIntent>()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given a gallery restore is in progress, the user taps Cancel, expected current category count and cancel intent`() {
        // Given
        val state =
            BackupState(isBusy = true, progress = BackupProgress(BackupCategory.GALLERY, 2, 5))
        val category = Localization.string("backup_category_gallery")

        // When
        showDialogs(state)
        compose.onNodeWithText(Localization.string("cancel")).performClick()

        // Then
        compose.onNodeWithText("$category · 2 / 5").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(BackupIntent.CancelWork), intents) }
    }

    @Test
    fun `given a backup stage has no total count, progress is rendered, expected the completed count alone`() {
        // Given
        val state = BackupState(isBusy = true, progress = BackupProgress(null, 3, 0))

        // When
        showDialogs(state)

        // Then
        compose.onNodeWithText("3").assertIsDisplayed()
    }

    @Test
    fun `given backup export has started without progress, feedback is rendered, expected a working status`() {
        // Given
        val state = BackupState(isExporting = true)

        // When
        showDialogs(state)

        // Then
        compose.onNodeWithText(Localization.string("backup_working")).assertIsDisplayed()
    }

    @Test
    fun `given restore has conflicting provider settings, replacement is confirmed, expected the provider name and explicit consent intent`() {
        // Given
        val provider = ServerSource.AUTOMATIC1111.key
        val state =
            BackupState(conflict = BackupRestoreResult.Conflict(setOf(provider), "revision"))

        // When
        showDialogs(state)
        compose.onNodeWithText(Localization.string("backup_replace_providers")).performClick()

        // Then
        compose.onNodeWithText(
            Localization.string("backup_conflict_description", providerName(provider)),
        ).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(BackupIntent.ConfirmProviderReplacement), intents)
        }
    }

    @Test
    fun `given restore requests permission to replace providers, the user dismisses it, expected the conflict dismissal intent`() {
        // Given
        val conflict =
            BackupRestoreResult.Conflict(setOf(ServerSource.AUTOMATIC1111.key), "revision")

        // When
        showDialogs(BackupState(conflict = conflict))
        compose.onNodeWithText(Localization.string("backup_cancel")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(BackupIntent.DismissConflict), intents) }
    }

    @Test
    fun `given a restore partially committed data, feedback is acknowledged, expected committed count skipped items and retained credentials notice`() {
        // Given
        val provider = ServerSource.AUTOMATIC1111.key
        val result = BackupRestoreResult.Finished(
            completed = setOf(BackupCategory.GALLERY),
            skippedCount = 2,
            hasFailed = true,
            importedCounts = mapOf(BackupCategory.GALLERY to 3L),
            notices = listOf(BackupRestoreNotice.SharedCredentialsRetained(setOf(provider))),
        )
        val messages = listOf(
            Localization.string("backup_partial"),
            Localization.string("backup_category_gallery") + ": 3",
            Localization.string("backup_shared_credentials_retained", providerName(provider)),
            Localization.string("backup_skipped", 2),
        )

        // When
        showDialogs(BackupState(result = result, isFeedbackVisible = true))
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        compose.onNodeWithText(messages.joinToString("\n\n")).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(BackupIntent.DismissFeedback), intents) }
    }

    @Test
    fun `given a completed restore with no omitted entries, feedback is rendered, expected success title and imported count`() {
        // Given
        val result = BackupRestoreResult.Finished(
            completed = setOf(BackupCategory.GALLERY),
            skippedCount = 0,
            hasFailed = false,
            importedCounts = mapOf(BackupCategory.GALLERY to 1L),
        )

        // When
        showDialogs(BackupState(result = result, isFeedbackVisible = true))

        // Then
        compose.onNodeWithText(Localization.string("backup_restored")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("backup_category_gallery") + ": 1")
            .assertIsDisplayed()
    }

    @Test
    fun `given backup export failed before completing, the user acknowledges feedback, expected backup error and dismissal intent`() {
        // Given
        val state = BackupState(isFeedbackVisible = true, hasError = true)

        // When
        showDialogs(state)
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("backup_error")).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(BackupIntent.DismissFeedback), intents) }
    }

    @Test
    fun `given ongoing backup cleanup after leaving the screen, feedback is rendered, expected no stale progress or cancellation dialog`() {
        // Given
        val state = BackupState(
            isLeaving = true,
            isBusy = true,
            hasCanceled = true,
            isFeedbackVisible = true
        )

        // When
        showDialogs(state)

        // Then
        compose.onNodeWithText(Localization.string("backup_title")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("backup_canceled")).assertDoesNotExist()
    }

    /**
     * Renders operation feedback with the application's normal Material dialogs and captures its intents.
     *
     * @param state Screen state passed to the backup dialog renderer.
     *
     * @author Dmitriy Moroz
     */
    private fun showDialogs(state: BackupState) {
        compose.setContent {
            MaterialTheme {
                BackupDialogs(state) { intents += it }
            }
        }
    }
}
