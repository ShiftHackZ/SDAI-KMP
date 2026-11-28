package com.shifthackz.aisdv1.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Protects the payment discriminator's stable transport keys and forward-compatible fallback.
 *
 * @author Dmitriy Moroz
 */
class DonationOptionKindTest {
    @Test
    fun `given donation payment kinds, published keys are resolved, expected typed crypto and link operations`() {
        // Given
        val keys = listOf("crypto", "link")
        // When
        val kinds = keys.map(DonationOptionKind::fromKey)
        // Then
        assertEquals(listOf(DonationOptionKind.CRYPTO, DonationOptionKind.LINK), kinds)
        assertEquals(keys, kinds.map { it.key })
    }

    @Test
    fun `given donation payment kinds with future or empty keys, identifiers are resolved, expected safe unknown operation without rejection`() {
        // Given
        val keys = listOf("future", "", "CRYPTO", "unknown")
        // When
        val kinds = keys.map(DonationOptionKind::fromKey)
        // Then
        assertEquals(List(keys.size) { DonationOptionKind.UNKNOWN }, kinds)
    }
}
