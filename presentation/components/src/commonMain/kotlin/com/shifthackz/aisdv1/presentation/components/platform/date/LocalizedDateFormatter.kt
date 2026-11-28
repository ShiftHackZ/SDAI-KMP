package com.shifthackz.aisdv1.presentation.components.platform.date

/**
 * Formats an ISO date using the app language and the device region when they match.
 * Keeps the original text if the date cannot be parsed.
 *
 * @param isoDate ISO yyyy-MM-dd date-only value; unrecognized text is retained.
 * @param languageCode Active app language.
 * @author Dmitriy Moroz
 */
expect fun formatLocalizedDate(isoDate: String, languageCode: String): String
