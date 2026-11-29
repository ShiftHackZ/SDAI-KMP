package com.shifthackz.aisdv1.presentation.backup.preview

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.backup.BackupScreenMode
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks action availability in the actual backup selection screen using its preview data.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class BackupPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given backup preview with categories selected, create screen renders, expected Create backup available`() {
        // Given
        val scenario = BackupSettingsPreviewParameterProvider().values.single {
            it.name == "Create · All selected"
        }

        // When
        compose.setContent { BackupPreview(BackupScreenMode.SETTINGS, scenario) }

        // Then
        compose.onNodeWithText(Localization.string("backup_create")).assertIsEnabled()
    }

    @Test
    fun `given backup preview with no categories selected, create screen renders, expected Create backup disabled`() {
        // Given
        val scenario = BackupSettingsPreviewParameterProvider().values.single {
            it.name == "Create · None selected"
        }

        // When
        compose.setContent { BackupPreview(BackupScreenMode.SETTINGS, scenario) }

        // Then
        compose.onNodeWithText(Localization.string("backup_create")).assertIsNotEnabled()
    }

    @Test
    fun `given backup preview after successful export, create screen renders, expected completion action replaces Create backup`() {
        // Given
        val scenario = BackupSettingsPreviewParameterProvider().values.single {
            it.name == "Create · Export acknowledged"
        }

        // When
        compose.setContent { BackupPreview(BackupScreenMode.SETTINGS, scenario) }

        // Then
        compose.onNodeWithText(Localization.string("backup_done")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("backup_create")).assertDoesNotExist()
    }

    @Test
    fun `given backup restore preview with a readable archive and selected categories, restore screen renders, expected restore action available`() {
        // Given
        val scenario = BackupSettingsPreviewParameterProvider().values.single {
            it.name == "Restore · Archive selected"
        }

        // When
        compose.setContent { BackupPreview(BackupScreenMode.SETTINGS, scenario) }

        // Then
        compose.onNodeWithText(Localization.string("backup_restore")).assertIsEnabled()
    }

    @Test
    fun `given backup restore preview with an archive and cleared selection, restore screen renders, expected restore action disabled`() {
        // Given
        val scenario = BackupSettingsPreviewParameterProvider().values.single {
            it.name == "Restore · No categories selected"
        }

        // When
        compose.setContent { BackupPreview(BackupScreenMode.SETTINGS, scenario) }

        // Then
        compose.onNodeWithText(Localization.string("backup_restore")).assertIsNotEnabled()
    }
}
