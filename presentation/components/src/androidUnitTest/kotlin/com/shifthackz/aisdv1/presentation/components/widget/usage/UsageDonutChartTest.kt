package com.shifthackz.aisdv1.presentation.components.widget.usage

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.model.UsageCategory
import com.shifthackz.aisdv1.presentation.components.model.UsageItem
import com.shifthackz.aisdv1.presentation.components.model.UsageState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.cos
import kotlin.math.sin

/**
 * Drives the storage usage chart with touches in its segments, center and outer margin.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h900dp-mdpi")
class UsageDonutChartTest {
    @get:Rule
    val compose = createComposeRule()

    private val history = mutableListOf<UsageCategory?>()
    private val state = mutableStateOf(UsageState())

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given two equal storage categories, their opposite ring segments are tapped, expected both categories selected then total restored in the center`() {
        // Given
        render(listOf(UsageItem(UsageCategory.CACHE, 1024), UsageItem(UsageCategory.GALLERY, 1024)))

        // When
        tapChart(angle = 90.0)
        tapChart(angle = 270.0)
        tapChart(angle = 0.0, radius = 0f)

        // Then
        compose.runOnIdle {
            assertEquals(listOf(UsageCategory.CACHE, UsageCategory.GALLERY, null), history)
        }
        compose.onNodeWithText(Localization.string("settings_usage_total")).assertIsDisplayed()
    }

    @Test
    fun `given storage consists of one category, a tap hits the ring and then a corner, expected the single category and then total`() {
        // Given
        render(listOf(UsageItem(UsageCategory.GALLERY, 4096)))

        // When
        tapChart(angle = 220.0)
        tapChart(angle = 45.0, radius = 160f)

        // Then
        compose.runOnIdle { assertEquals(listOf(UsageCategory.GALLERY, null), history) }
    }

    @Test
    fun `given one stored category is much smaller than the other, its ring end is tapped, expected the small category remains selectable`() {
        // Given
        render(
            listOf(
                UsageItem(UsageCategory.GALLERY, 1_000_000),
                UsageItem(UsageCategory.CACHE, 1)
            )
        )

        // When
        tapChart(angle = 357.0)

        // Then
        compose.runOnIdle { assertEquals(listOf(UsageCategory.CACHE), history) }
        compose.onNodeWithText(UsageCategory.CACHE.title()).assertIsDisplayed()
    }

    @Test
    fun `given the storage chart has no positive category counts, the empty ring is tapped, expected no category selected`() {
        // Given
        render(listOf(UsageItem(UsageCategory.GALLERY, 0)))

        // When
        tapChart(angle = 90.0)

        // Then
        compose.runOnIdle { assertEquals(listOf<UsageCategory?>(null), history) }
        compose.onNodeWithText(Localization.string("settings_usage_total")).assertIsDisplayed()
    }

    @Test
    fun `given a selected category is highlighted, the outer edge of its thicker segment is tapped, expected the highlighted category retained`() {
        // Given
        render(listOf(UsageItem(UsageCategory.GALLERY, 4096)))

        // When
        tapChart(angle = 90.0)
        tapChart(angle = 90.0, radius = 120f)

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(UsageCategory.GALLERY, UsageCategory.GALLERY),
                history
            )
        }
        compose.onNodeWithText(UsageCategory.GALLERY.title()).assertIsDisplayed()
    }

    /**
     * Holds category selection in the chart owner, as on the storage usage screen.
     *
     * @param items Measured usage rows provided to the chart.
     *
     * @author Dmitriy Moroz
     */
    private fun render(items: List<UsageItem>) {
        state.value = UsageState(items = items)
        compose.setContent {
            MaterialTheme {
                UsageDonutChart(
                    usage = state.value,
                    onSelect = {
                        history += it
                        state.value = state.value.copy(selectedCategory = it)
                    },
                    modifier = Modifier.testTag(CHART),
                )
            }
        }
    }

    /**
     * Sends a real pointer tap in chart coordinates at the fixture's mdpi density.
     *
     * @param angle Clockwise degrees from the top of the ring.
     * @param radius Pixel distance from the center.
     *
     * @author Dmitriy Moroz
     */
    private fun tapChart(angle: Double, radius: Float = 100f) {
        val radians = Math.toRadians(angle)
        compose.onNodeWithTag(CHART).performTouchInput {
            click(
                center + Offset(
                    (sin(radians) * radius).toFloat(),
                    (-cos(radians) * radius).toFloat()
                )
            )
        }
    }

    private companion object {
        const val CHART = "storage-chart"
    }
}
