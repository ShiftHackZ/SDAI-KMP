package com.shifthackz.aisdv1.presentation.components.widget.catalog

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks the single catalog feedback component used by configuration and donation recovery.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h800dp")
class CatalogStatusCardTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String

    @Before
    fun useEnglish() {
        previousLanguage = Localization.currentLanguageCode(); Localization.setLanguageCode("en")
    }

    @After
    fun restoreLanguage() {
        Localization.setLanguageCode(previousLanguage)
    }

    @Test
    fun `given shared catalog status with a download failure, Retry is clicked, expected supplied feedback and one callback`() {
        // Given
        var retries = 0
        compose.setContent {
            MaterialTheme {
                CatalogStatusCard(
                    "Download unavailable",
                    "Check the connection",
                    true,
                    false,
                    { retries++ })
            }
        }
        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()
        // Then
        compose.onNodeWithText("Download unavailable").assertIsDisplayed()
        compose.onNodeWithText("Check the connection").assertIsDisplayed()
        compose.onNodeWithText(Localization.string("retry")).assertWidthIsAtLeast(144.dp)
        assertEquals(1, retries)
    }

    @Test
    fun `given shared catalog status during refresh, card is composed, expected disabled loading action with stable minimum width`() {
        // Given
        compose.setContent {
            MaterialTheme {
                CatalogStatusCard(
                    "Download unavailable",
                    "Saved content remains usable",
                    true,
                    true,
                    {})
            }
        }
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("loading")).assertIsNotEnabled()
        compose.onNodeWithText(Localization.string("loading")).assertWidthIsAtLeast(144.dp)
        compose.onNodeWithText("Saved content remains usable").assertIsDisplayed()
    }

    @Test
    fun `given shared catalog status with a successful empty publication, Retry is clicked, expected empty feedback and callback`() {
        // Given
        var retries = 0
        compose.setContent {
            MaterialTheme {
                CatalogStatusCard(
                    "No models",
                    "Try again later",
                    false,
                    false,
                    { retries++ })
            }
        }
        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()
        // Then
        compose.onNodeWithText("No models").assertIsDisplayed()
        assertEquals(1, retries)
    }
}
