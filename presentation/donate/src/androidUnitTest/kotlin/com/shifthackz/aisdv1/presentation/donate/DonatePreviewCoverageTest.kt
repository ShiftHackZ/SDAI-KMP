package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import com.shifthackz.aisdv1.presentation.donate.preview.DonatePreviewParameterProvider
import com.shifthackz.aisdv1.presentation.donate.preview.TipJarPreviewParameterProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the preview picker representative of platform tab sets and loading, recovery and payment states.
 *
 * @author Dmitriy Moroz
 */
class DonatePreviewCoverageTest {
    @Test
    fun `given donation container previews, available tabs are inspected, expected platform configurations with valid selected content`() {
        // Given
        val cases = DonatePreviewParameterProvider().values.toList()
        // When
        val store = cases.filter { DonateScreenTab.TIP_JAR in it.tabs }
        val external = cases.filter { DonateScreenTab.DONATION_OPTIONS in it.tabs }
        // Then
        assertTrue(cases.all { it.tab in it.tabs })
        assertTrue(store.isNotEmpty())
        assertTrue(external.isNotEmpty())
        assertTrue(store.all { DonateScreenTab.DONATION_OPTIONS !in it.tabs })
        assertTrue(store.any { it.tab == DonateScreenTab.SUPPORTERS })
        assertTrue(store.any { it.tab == DonateScreenTab.TIP_JAR && it.tips.hasError })
        assertTrue(store.any { it.tab == DonateScreenTab.TIP_JAR && it.tips.isLoading })
        assertTrue(store.any { it.tab == DonateScreenTab.TIP_JAR && it.tips.products.isNotEmpty() })
    }

    @Test
    fun `given tip jar previews, named states are inspected, expected loading recovery and distinct payment feedback coverage`() {
        // Given
        val provider = TipJarPreviewParameterProvider()
        val cases = provider.values.toList()
        // When
        val states = cases.map { it.state }
        // Then
        assertEquals(cases.size, cases.map { it.name }.distinct().size)
        cases.forEachIndexed { index, scenario ->
            assertEquals(
                scenario.name,
                provider.getDisplayName(index)
            )
        }
        assertTrue(states.any { it.isLoading && !it.hasError })
        assertTrue(states.any { it.isLoading && it.hasError })
        assertTrue(states.any { !it.isLoading && !it.hasError && it.products.isEmpty() })
        assertTrue(states.any { it.hasError && it.products.isNotEmpty() })
        assertTrue(states.any { it.isPurchasing })
        assertTrue(states.any { it.hasPendingNotice && !it.hasCompletedTip })
        assertTrue(states.any { !it.hasPendingNotice && it.hasCompletedTip })
        assertTrue(states.any { it.hasPendingNotice && it.hasCompletedTip })
        assertTrue(states.any { it.products.size == 1 })
    }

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
        val payments =
            cases.filter { it.tab == DonateScreenTab.DONATION_OPTIONS }.map { it.options }
        val supporters = cases.filter { it.tab == DonateScreenTab.SUPPORTERS }.map { it.supporters }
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
        val states = cases.map { it.options }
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
        val options = cases.flatMap { it.options.donationGroups }.flatMap { it.options }
        // Then
        assertTrue(options.any { it.kind == DonationOptionKind.LINK })
        assertTrue(options.any { option -> option.assets.any { it.icon == "unknown" } })
        assertTrue(cases.any { it.firstVisibleItem > 0 && it.tab == DonateScreenTab.SUPPORTERS })
        assertTrue(cases.any { it.firstVisibleItem > 0 && it.tab == DonateScreenTab.DONATION_OPTIONS })
    }
}
