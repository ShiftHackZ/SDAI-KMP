package com.shifthackz.aisdv1.presentation.components.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.IntSize
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises component preview layout in the compact Android Studio inspection environment.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h800dp")
class ComponentPreviewLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given shared component preview catalog, each example renders at compact width, expected visible content or its documented empty state`() {
        // Given
        Localization.setLanguageCode("en")
        val scenarios = componentPreviewProviders().flatMap { it.values.toList() }
        val selected = mutableStateOf(scenarios.first())
        var contentSize = IntSize.Zero

        // When
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                ComponentPreviewTheme {
                    val scenario = selected.value
                    key(scenario) {
                        Box(Modifier.onSizeChanged { contentSize = it }) {
                            scenario.content()
                        }
                    }
                }
            }
        }

        // Then
        for (scenario in scenarios) {
            compose.runOnUiThread {
                if (selected.value != scenario) {
                    contentSize = IntSize.Zero
                    selected.value = scenario
                }
            }
            if (scenario.name == "BackgroundWorkWidget · Hidden") {
                val status = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) or
                        SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
                assertTrue(
                    scenario.name,
                    compose.onAllNodes(status).fetchSemanticsNodes().isEmpty()
                )
            } else {
                val hasOverlay = compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 1
                compose.runOnIdle {
                    val hasContent = contentSize.width > 0 && contentSize.height > 0
                    assertTrue(scenario.name, hasContent || hasOverlay)
                }
            }
        }
    }
}
