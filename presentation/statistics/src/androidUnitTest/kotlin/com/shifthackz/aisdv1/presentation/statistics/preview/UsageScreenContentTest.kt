package com.shifthackz.aisdv1.presentation.statistics.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.model.UsageCategory
import com.shifthackz.aisdv1.presentation.statistics.networkusage.NetworkUsageIntent
import com.shifthackz.aisdv1.presentation.statistics.networkusage.NetworkUsagePreviewParameterProvider
import com.shifthackz.aisdv1.presentation.statistics.networkusage.NetworkUsageScreenContent
import com.shifthackz.aisdv1.presentation.statistics.storageusage.StorageUsageIntent
import com.shifthackz.aisdv1.presentation.statistics.storageusage.StorageUsageModal
import com.shifthackz.aisdv1.presentation.statistics.storageusage.StorageUsagePreviewParameterProvider
import com.shifthackz.aisdv1.presentation.statistics.storageusage.StorageUsageScreenContent
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises confirmation boundaries and checks that displayed usage actions carry their category.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class UsageScreenContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given a pending storage category deletion, Delete is selected, expected only that category confirmed`() {
        // Given
        val cases = StorageUsagePreviewParameterProvider().values.filter {
            it.screenModal is StorageUsageModal.ClearCategory
        }.toList()
        var scenario by mutableStateOf(cases.first())
        val intents = mutableListOf<StorageUsageIntent>()
        compose.setContent {
            key(scenario.usage.selectedCategory) {
                StatisticsPreviewTheme {
                    StorageUsageScreenContent(state = scenario, processIntent = intents::add)
                }
            }
        }

        // When
        for (case in cases) {
            compose.runOnUiThread { scenario = case }
            compose.onNodeWithText(Localization.string("settings_usage_delete_category_title"))
                .assertIsDisplayed()
            compose.onNodeWithText(Localization.string("delete")).performClick()
        }

        // Then
        assertEquals(
            cases.map { StorageUsageIntent.ConfirmClearCategory(requireNotNull(it.usage.selectedCategory)) },
            intents,
        )
    }

    @Test
    fun `given Clear all confirmation with varying category counts, Delete is selected, expected exactly the listed categories confirmed`() {
        // Given
        val cases = StorageUsagePreviewParameterProvider().values.filter {
            it.screenModal is StorageUsageModal.ClearAll
        }.toList()
        var scenario by mutableStateOf(cases.first())
        val intents = mutableListOf<StorageUsageIntent>()
        compose.setContent {
            key(scenario.usage.items.size) {
                StatisticsPreviewTheme {
                    StorageUsageScreenContent(state = scenario, processIntent = intents::add)
                }
            }
        }

        // When
        for (case in cases) {
            compose.runOnUiThread { scenario = case }
            compose.onNodeWithText(Localization.string("settings_usage_delete_all_title"))
                .assertIsDisplayed()
            compose.onNodeWithText(Localization.string("delete")).performClick()
        }

        // Then
        assertEquals(cases.map { case ->
            StorageUsageIntent.ConfirmClearAll(case.usage.items.map { it.category })
        }, intents)
    }

    @Test
    fun `given network usage with generation traffic selected, Reset is pressed, expected a single reset request`() {
        // Given
        val state = NetworkUsagePreviewParameterProvider().values.first {
            it.usage.selectedCategory == UsageCategory.TRAFFIC_INFERENCE
        }
        val intents = mutableListOf<NetworkUsageIntent>()
        compose.setContent {
            StatisticsPreviewTheme {
                NetworkUsageScreenContent(state = state, processIntent = intents::add)
            }
        }

        // When
        compose.onNodeWithText(Localization.string("settings_usage_reset_network")).performClick()

        // Then
        assertEquals(listOf(NetworkUsageIntent.ResetStatistics), intents)
    }
}
