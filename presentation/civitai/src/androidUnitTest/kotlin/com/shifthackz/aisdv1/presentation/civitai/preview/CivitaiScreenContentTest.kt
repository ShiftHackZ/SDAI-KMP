package com.shifthackz.aisdv1.presentation.civitai.preview

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.CivitaiAccount
import com.shifthackz.aisdv1.domain.entity.CivitaiUpload
import com.shifthackz.aisdv1.domain.entity.CivitaiUploadStatus
import com.shifthackz.aisdv1.presentation.civitai.history.CivitaiHistoryContent
import com.shifthackz.aisdv1.presentation.civitai.history.CivitaiHistoryIntent
import com.shifthackz.aisdv1.presentation.civitai.history.CivitaiHistoryState
import com.shifthackz.aisdv1.presentation.civitai.settings.CivitaiContent
import com.shifthackz.aisdv1.presentation.civitai.settings.CivitaiIntent
import com.shifthackz.aisdv1.presentation.civitai.settings.CivitaiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks local Civitai navigation and public-sharing controls through the rendered screen content.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class CivitaiScreenContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given signed out Civitai settings, History is selected, expected history allowed and automatic sharing disabled`() {
        // Given
        val intents = mutableListOf<CivitaiIntent>()
        compose.setContent {
            CivitaiPreviewTheme {
                CivitaiContent(CivitaiState(isBusy = false), intents::add, openUrl = {})
            }
        }

        // When
        compose.onNodeWithText(Localization.string("civitai_history")).performClick()

        // Then
        assertEquals(listOf(CivitaiIntent.OpenHistory), intents)
        compose.onNodeWithText(Localization.string("civitai_auto_upload")).assertIsNotEnabled()
        compose.onNodeWithText(Localization.string("civitai_sign_in")).assertIsDisplayed()
    }

    @Test
    fun `given an authorized Civitai account with pending consent, the user confirms, expected one explicit enable confirmation`() {
        // Given
        val account = CivitaiAccount(id = 1, username = "sample_creator")
        val state = CivitaiState(account = account, isBusy = false, shouldConfirmAutoUpload = true)
        val intents = mutableListOf<CivitaiIntent>()
        compose.setContent {
            CivitaiPreviewTheme { CivitaiContent(state, intents::add, openUrl = {}) }
        }

        // When
        compose.onNodeWithText(Localization.string("civitai_enable")).performClick()

        // Then
        assertEquals(listOf(CivitaiIntent.ConfirmAutoUpload), intents)
    }

    @Test
    fun `given Civitai receipt history with a read failure, Retry is selected, expected one history retry intent`() {
        // Given
        val intents = mutableListOf<CivitaiHistoryIntent>()
        compose.setContent {
            CivitaiPreviewTheme {
                CivitaiHistoryContent(
                    CivitaiHistoryState(isLoading = false, hasFailed = true),
                    intents::add,
                    openUrl = {},
                )
            }
        }

        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()

        // Then
        assertEquals(1, intents.count { it == CivitaiHistoryIntent.Retry })
        compose.onNodeWithText(Localization.string("error_generic")).assertIsDisplayed()
    }

    @Test
    fun `given receipt history with a published upload, its row is selected, expected the published URL requested`() {
        // Given
        val receipt = CivitaiUpload(
            id = 3,
            imageId = 11,
            accountId = 1,
            url = "https://civitai.com/posts/1001",
            createdAt = 1_700_000_000_000L,
            imageCreatedAt = 1_699_999_000_000L,
            imageRevision = "revision-1",
            status = CivitaiUploadStatus.PUBLISHED,
        )
        val openedUrls = mutableListOf<String>()
        val state = CivitaiHistoryState(
            itemIds = listOf(receipt.id, 5L),
            uploads = listOf(receipt),
            isLoading = false,
        )
        compose.setContent {
            CivitaiPreviewTheme {
                CivitaiHistoryContent(state, processIntent = {}, openUrl = openedUrls::add)
            }
        }

        // When
        compose.onNodeWithText(requireNotNull(receipt.url)).performClick()

        // Then
        assertEquals(listOf(receipt.url), openedUrls)
    }

    @Test
    fun `given Civitai history without receipts, the screen opens, expected first upload guidance`() {
        // Given
        val state = CivitaiHistoryState(isLoading = false)

        // When
        compose.setContent {
            CivitaiPreviewTheme { CivitaiHistoryContent(state, processIntent = {}, openUrl = {}) }
        }

        // Then
        compose.onNodeWithText(Localization.string("civitai_history_empty")).assertIsDisplayed()
    }
}
