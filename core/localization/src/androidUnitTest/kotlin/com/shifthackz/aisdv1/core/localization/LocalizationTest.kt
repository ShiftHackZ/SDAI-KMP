package com.shifthackz.aisdv1.core.localization

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks language selection and formatting against the app's bundled Android catalogs.
 *
 * @author Dmitriy Moroz
 */
class LocalizationTest {
    private val originalLanguage = Localization.currentLanguageCode()

    @After
    fun restoreLanguage() {
        Localization.setLanguageCode(originalLanguage)
    }

    @Test
    fun `given a regional Ukrainian selection, history metadata is formatted, expected base language and correctly ordered placeholders`() {
        // Given
        Localization.setLanguageCode("UK_ua")

        // When
        val value = Localization.string("history_result_meta", 768, 640, 24, 6.5)

        // Then
        assertEquals("uk", Localization.currentLanguageCode())
        assertEquals("768x640 | кроків: 24 | CFG 6.5", value)
    }

    @Test
    fun `given an unsupported language, a known and a missing key are requested, expected English and the original key respectively`() {
        // Given
        Localization.setLanguageCode("zz-ZZ")
        val missing = "no_such_translation_key"

        // When
        val existingValue = Localization.string("next")
        val missingValue = Localization.string(missing)

        // Then
        assertEquals(Localization.DEFAULT_LANGUAGE_CODE, Localization.currentLanguageCode())
        assertEquals("Next", existingValue)
        assertEquals(missing, missingValue)
    }

    @Test
    fun `given a saved language override, language is reset to the platform default, expected device catalog selected`() {
        // Given
        val originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
        Localization.setLanguageCode("uk")

        // When
        try {
            Localization.setLanguageCode(null)

            // Then
            assertEquals("en", Localization.currentLanguageCode())
            assertEquals("Next", Localization.string("next"))
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `given localized donation cards, support copy and network labels are resolved, expected all bundled languages retain the network name`() {
        // Given
        val keys = setOf("donate_support_explanation", "donate_network_label")
        val languages = listOf("en", "de", "ru", "tr", "uk", "zh")
        val network = "Ethereum (ERC-20)"

        // When
        val labels = languages.map { code ->
            Localization.string(
                "donate_network_label",
                network,
                languageCode = code
            )
        }

        // Then
        languages.forEach { code ->
            val catalog = Localization.strings(code)
            assertTrue(catalog.keys.containsAll(keys))
            assertTrue(catalog.getValue("donate_support_explanation").isNotBlank())
            assertFalse("donate_network_notice" in catalog)
        }
        assertEquals("Network: $network", labels.first())
        assertTrue(labels.all {
            it.contains(network) && it.length > network.length && !it.contains(
                '%'
            )
        })
    }
}
