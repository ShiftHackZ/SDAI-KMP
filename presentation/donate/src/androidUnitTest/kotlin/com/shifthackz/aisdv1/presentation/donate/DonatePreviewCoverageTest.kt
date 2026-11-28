package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import com.shifthackz.aisdv1.presentation.donate.preview.DonatePreviewParameterProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the preview picker representative of both tabs and the retry and offline states.
 *
 * @author Dmitriy Moroz
 */
class DonatePreviewCoverageTest {
    @Test
    fun `given donation preview catalog, scenarios are enumerated, expected unique descriptive picker names`() {
        // Given
        val provider = DonatePreviewParameterProvider()
        // When
        val cases = provider.values.toList()
        // Then
        assertTrue(cases.size >= 30)
        assertEquals(cases.size, cases.map { it.name }.distinct().size)
        cases.forEachIndexed { index, scenario ->
            assertEquals(
                scenario.name,
                provider.getDisplayName(index)
            )
        }
    }

    @Test
    fun `given donation preview catalog, content states are inspected, expected both tabs loading empty and populated`() {
        // Given
        val cases = DonatePreviewParameterProvider().values.toList()
        // When
        val payments = cases.map { it.state }.filter { !it.isSupportersTab }
        val supporters = cases.map { it.state }.filter { it.isSupportersTab }
        // Then
        assertTrue(payments.any { it.isLoadingOptions })
        assertTrue(payments.any { !it.isLoadingOptions && it.donationGroups.isEmpty() })
        assertTrue(payments.any { it.donationGroups.isNotEmpty() })
        assertTrue(supporters.any { it.isLoadingSupporters })
        assertTrue(supporters.any { !it.isLoadingSupporters && it.supporters.isEmpty() })
        assertTrue(supporters.any { it.supporters.isNotEmpty() })
    }

    @Test
    fun `given donation preview catalog, recovery states are inspected, expected cached uncached and busy retries`() {
        // Given
        val cases = DonatePreviewParameterProvider().values.toList()
        // When
        val states = cases.map { it.state }
        // Then
        assertTrue(states.any { it.hasOptionsError && !it.isLoadingOptions })
        assertTrue(states.any { it.hasOptionsError && it.isLoadingOptions })
        assertTrue(states.any { it.isUsingCachedOptions && !it.isLoadingOptions })
        assertTrue(states.any { it.isUsingCachedOptions && it.isLoadingOptions })
    }

    @Test
    fun `given donation preview catalog, payment kinds and scrolled lists are inspected, expected currency fallback links and both long-list positions`() {
        // Given
        val cases = DonatePreviewParameterProvider().values.toList()
        // When
        val options = cases.flatMap { it.state.donationGroups }.flatMap { it.options }
        // Then
        assertTrue(options.any { it.kind == DonationOptionKind.LINK })
        assertTrue(options.any { option -> option.assets.any { it.icon == "unknown" } })
        assertTrue(cases.any { it.firstVisibleItem > 0 && it.state.isSupportersTab })
        assertTrue(cases.any { it.firstVisibleItem > 0 && !it.state.isSupportersTab })
    }
}
