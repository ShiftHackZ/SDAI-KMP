package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w756dp-h1024dp")
class DonateContainerTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String
    private val selections = mutableListOf<DonateScreenTab>()
    private val tabs = setOf(DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS)

    @Before
    fun useEnglish() {
        previousLanguage = Localization.currentLanguageCode()
        Localization.setLanguageCode("en")
    }

    @After
    fun restoreLanguage() {
        Localization.setLanguageCode(previousLanguage)
    }

    @Test
    fun `given configured donation container, supporters then options are selected, expected enum navigation and retained peer pages`() {
        // Given
        render()

        // When
        compose.onNode(hasText(Localization.string("donate_supporters_tab")) and hasClickAction())
            .performClick()
        compose.waitForIdle()

        // Then
        assertEquals(DonateScreenTab.SUPPORTERS, selections.first())
        compose.onNodeWithText("Supporter page").assertIsDisplayed()

        // When
        compose.onNode(hasText(Localization.string("donate_options_title")) and hasClickAction())
            .performClick()
        compose.waitForIdle()

        // Then
        assertEquals(DonateScreenTab.DONATION_OPTIONS, selections.last())
        compose.onNodeWithText("Options page").assertIsDisplayed()
    }

    @Test
    fun `given donation container, first page is swiped, expected supporters enum selection`() {
        // Given
        render()

        // When
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
            .performTouchInput { swipeLeft() }
        compose.waitForIdle()

        // Then
        assertEquals(DonateScreenTab.SUPPORTERS, selections.last())
        compose.onNodeWithText("Supporter page").assertIsDisplayed()
    }

    @Test
    fun `given donation container, Back is clicked, expected navigation callback without a business ViewModel`() {
        // Given
        var backCount = 0
        compose.setContent {
            MaterialTheme {
                DonateScreenContent(
                    tabs,
                    DonateScreenTab.DONATION_OPTIONS,
                    donateScreenStrings(),
                    {},
                    { backCount++ }) { _, _, _ -> }
            }
        }

        // When
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()

        // Then
        assertEquals(1, backCount)
    }

    @Test
    fun `given tip jar and supporters tab set, container composes pages, expected external tab is never composed`() {
        // Given
        val composed = mutableSetOf<DonateScreenTab>()
        val iosTabs = setOf(DonateScreenTab.TIP_JAR, DonateScreenTab.SUPPORTERS)

        // When
        compose.setContent {
            MaterialTheme {
                DonateScreenContent(
                    iosTabs,
                    DonateScreenTab.TIP_JAR,
                    donateScreenStrings(),
                    {},
                    {}) { tab, _, _ ->
                    composed += tab
                    Text(tab.name)
                }
            }
        }
        compose.waitForIdle()

        // Then
        assertEquals(iosTabs, composed)
        assertFalse(DonateScreenTab.DONATION_OPTIONS in composed)
    }

    private fun render() {
        compose.setContent {
            var selected by remember { mutableStateOf(DonateScreenTab.DONATION_OPTIONS) }
            MaterialTheme {
                DonateScreenContent(
                    tabs,
                    selected,
                    donateScreenStrings(),
                    { selections += it; selected = it },
                    {},
                    Modifier.fillMaxSize()
                ) { tab, _, _ ->
                    Text(if (tab == DonateScreenTab.SUPPORTERS) "Supporter page" else "Options page")
                }
            }
        }
    }
}
