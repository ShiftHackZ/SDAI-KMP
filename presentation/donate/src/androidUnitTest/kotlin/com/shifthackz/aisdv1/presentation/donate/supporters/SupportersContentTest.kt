package com.shifthackz.aisdv1.presentation.donate.supporters


import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.Supporter
import com.shifthackz.aisdv1.presentation.components.platform.date.formatLocalizedDate
import com.shifthackz.aisdv1.presentation.components.widget.item.SupporterItem
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the production donation renderer and platform actions through real Compose semantics.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w756dp-h1024dp")
class SupportersContentTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String
    private val ready = SupportersState(isLoadingSupporters = false)
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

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
    fun `given donation supporters before loading finishes, page is composed, expected progress independent of payment failure`() {
        // Given
        render(
            ready.copy(
                isLoadingSupporters = true,
            )
        )
        // When
        compose.waitForIdle()
        // Then
        compose.onAllNodes(progress).assertCountEquals(1)
        compose.onNodeWithText(Localization.string("donate_options_error")).assertDoesNotExist()
    }

    @Test
    fun `given donation supporters with no acknowledgements, page is composed, expected localized empty state`() {
        // Given
        render(ready.copy())
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("donate_supporters_empty")).assertIsDisplayed()
    }

    @Test
    fun `given donation supporters with messages, page is composed, expected names and acknowledgements displayed`() {
        // Given
        render(
            ready.copy(
                supporters = listOf(Supporter(1, "Alex", "2026-11-01", "Thank you"))
            )
        )
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText("Alex").assertIsDisplayed()
        compose.onNodeWithText("Thank you").assertIsDisplayed()
    }

    @Test
    fun `given supporter card with a long name, compact row is rendered, expected localized date stays on one line beside wrapping name`() {
        // Given
        val name = "A supporter with a long display name"
        val date = formatLocalizedDate("2026-11-01", "en")
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp)) {
                    SupporterItem(
                        supporter = Supporter(
                            1,
                            name,
                            "2026-11-01",
                            "Thank you"
                        )
                    )
                }
            }
        }
        // When
        compose.waitForIdle()
        // Then
        val dateBounds = compose.onNodeWithText(date).fetchSemanticsNode().boundsInRoot
        val nameBounds = compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(date)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertTrue(nameBounds.right <= dateBounds.left)
        compose.onNodeWithText("Thank you").assertIsDisplayed()
    }

    private fun render(state: SupportersState) {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    SupportersContent(state, supportersStrings(), rememberLazyListState(), true)
                }
            }
        }
    }
}
