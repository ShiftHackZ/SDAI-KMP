package com.shifthackz.aisdv1.presentation.web

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.ServerSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Exercises the production embedded browser screen and its Android back and progress behavior.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h900dp")
class WebUiScreenContentTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val state = mutableStateOf(WebUiState())
    private val events = mutableListOf<WebUiIntent>()
    private val url = "about:blank#provider"
    private val loading = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun `given provider configuration is loading, the toolbar Back is pressed, expected immediate app navigation and no browser`() {
        // Given
        render(state)

        // When
        pressToolbarBack()

        // Then
        compose.onNode(loading).assertIsDisplayed()
        compose.runOnIdle {
            assertNull(compose.activity.window.decorView.findWebView())
            assertEquals(listOf(WebUiIntent.NavigateBack), events)
        }
    }

    @Test
    fun `given a configured image provider, its page becomes available, expected provider label and Android browser configured`() {
        // Given
        render(state)

        // When
        compose.runOnIdle { state.value = WebUiState(loading = false, url = url) }

        // Then
        compose.onNodeWithText(Localization.string("srv_type_own")).assertIsDisplayed()
        compose.runOnIdle {
            val browser = checkNotNull(compose.activity.window.decorView.findWebView())
            assertEquals(url, shadowOf(browser).lastLoadedUrl)
            assertTrue(browser.settings.domStorageEnabled)
            assertTrue(browser.settings.javaScriptEnabled)
            assertTrue(browser.settings.supportZoom())
        }
    }

    @Test
    fun `given an unsupported provider has no WebUI URL, its screen finishes loading, expected no native browser instance`() {
        // Given
        state.value = WebUiState(loading = false, source = ServerSource.HORDE)

        // When
        render(state)

        // Then
        compose.onNodeWithText(Localization.string("srv_type_horde")).assertIsDisplayed()
        compose.runOnIdle { assertNull(compose.activity.window.decorView.findWebView()) }
    }

    @Test
    fun `given the Android browser has a previous page, toolbar Back is pressed, expected WebView history navigation`() {
        // Given
        state.value = WebUiState(loading = false, url = url)
        render(state)
        compose.runOnIdle {
            shadowOf(checkNotNull(compose.activity.window.decorView.findWebView())).setCanGoBack(
                true
            )
        }

        // When
        pressToolbarBack()

        // Then
        compose.runOnIdle {
            assertEquals(
                1,
                shadowOf(checkNotNull(compose.activity.window.decorView.findWebView())).goBackInvocations
            )
            assertTrue(events.isEmpty())
        }
    }

    @Test
    fun `given SwarmUI browser history exists, Android system Back is pressed, expected app navigation without opening browser history`() {
        // Given
        state.value = WebUiState(loading = false, source = ServerSource.SWARM_UI, url = url)
        render(state)
        compose.runOnIdle {
            shadowOf(checkNotNull(compose.activity.window.decorView.findWebView())).setCanGoBack(
                true
            )
        }

        // When
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

        // Then
        compose.runOnIdle {
            assertEquals(
                0,
                shadowOf(checkNotNull(compose.activity.window.decorView.findWebView())).goBackInvocations
            )
            assertEquals(listOf(WebUiIntent.NavigateBack), events)
        }
    }

    @Test
    fun `given a newly opened browser has no history, Android system Back is pressed, expected previous app route requested`() {
        // Given
        state.value = WebUiState(loading = false, url = url)
        render(state)
        compose.runOnIdle { assertNotNull(compose.activity.window.decorView.findWebView()) }

        // When
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

        // Then
        compose.runOnIdle { assertEquals(listOf(WebUiIntent.NavigateBack), events) }
    }

    @Test
    fun `given the WebUI starts with loading feedback, Android reports page finished then a new navigation, expected indicator follow browser events`() {
        // Given
        state.value = WebUiState(loading = false, url = url)
        render(state)
        compose.onNode(loading).assertIsDisplayed()

        // When
        compose.runOnIdle {
            val browser = checkNotNull(compose.activity.window.decorView.findWebView())
            browser.webViewClient.onPageFinished(browser, url)
        }
        compose.onNode(loading).assertDoesNotExist()
        compose.runOnIdle {
            val browser = checkNotNull(compose.activity.window.decorView.findWebView())
            browser.webViewClient.onPageStarted(browser, url, null)
        }

        // Then
        compose.onNode(loading).assertIsDisplayed()
    }

    /**
     * Mounts the production screen with provider state supplied by the test.
     *
     * @param provider Materialized screen state that can change while mounted.
     * @author Dmitriy Moroz
     */
    private fun render(provider: State<WebUiState>) {
        compose.setContent {
            MaterialTheme {
                WebUiScreenContent(state = provider.value, processIntent = { events.add(it) })
            }
        }
    }

    /**
     * Requests back through the screen's accessible toolbar control.
     *
     * @author Dmitriy Moroz
     */
    private fun pressToolbarBack() {
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
    }

    /**
     * Locates the native browser hosted under the production AndroidView container.
     *
     * @author Dmitriy Moroz
     */
    private fun View.findWebView(): WebView? {
        if (this is WebView) return this
        if (this !is ViewGroup) return null
        return (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findWebView() }
    }
}
