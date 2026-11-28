package com.shifthackz.aisdv1.presentation.components.platform.date

import java.text.DateFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Formats date-only content with native locale conventions while keeping its calendar day stable in UTC.
 *
 * @param isoDate ISO yyyy-MM-dd value, retained unchanged when parsing fails.
 * @param languageCode Active app language; the matching device region takes precedence.
 * @author Dmitriy Moroz
 */
actual fun formatLocalizedDate(isoDate: String, languageCode: String): String {
    val utc = TimeZone.getTimeZone("UTC")
    val position = ParsePosition(0)
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = utc
        isLenient = false
    }.parse(isoDate, position) ?: return isoDate
    if (position.index != isoDate.length) return isoDate

    val deviceLocale = Locale.getDefault(Locale.Category.FORMAT)
    val displayLocale =
        deviceLocale.takeIf { it.language == languageCode } ?: Locale.forLanguageTag(languageCode)
    return DateFormat.getDateInstance(DateFormat.MEDIUM, displayLocale).apply {
        timeZone = utc
    }.format(date)
}
