package com.shifthackz.aisdv1.presentation.components.platform.date

import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.timeZoneForSecondsFromGMT

/**
 * Formats date-only content with native locale conventions while keeping its calendar day stable in UTC.
 *
 * @param isoDate ISO yyyy-MM-dd value, retained unchanged when parsing fails.
 * @param languageCode Active app language; the matching device region takes precedence.
 * @author Dmitriy Moroz
 */
actual fun formatLocalizedDate(isoDate: String, languageCode: String): String {
    val utc = NSTimeZone.timeZoneForSecondsFromGMT(0)
    val date = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = "en_US_POSIX")
        timeZone = utc
        dateFormat = "yyyy-MM-dd"
    }.dateFromString(isoDate) ?: return isoDate

    val deviceLocale = NSLocale.currentLocale
    val displayLocale = deviceLocale.takeIf { it.languageCode == languageCode } ?: NSLocale(
        localeIdentifier = languageCode
    )
    return NSDateFormatter().apply {
        locale = displayLocale
        timeZone = utc
        dateStyle = NSDateFormatterMediumStyle
    }.stringFromDate(date)
}
