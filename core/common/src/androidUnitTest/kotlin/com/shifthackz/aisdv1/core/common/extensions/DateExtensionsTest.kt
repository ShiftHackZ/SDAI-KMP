package com.shifthackz.aisdv1.core.common.extensions

import java.util.Calendar
import org.junit.Assert
import org.junit.Test
import java.util.Date

/**
 * Checks calendar boundaries and date conversions used by the gallery.
 *
 * @author Dmitriy Moroz
 */
class DateExtensionsTest {

    companion object {
        private val date = Date(894333955000) // 1998-05-05 05:05:55
    }

    @Test
    fun `given date 05_05_1998, then getRawDay, expected 5`() {
        val expected = 5
        val actual = date.getRawDay()
        Assert.assertEquals(expected, actual)
    }

    @Test
    fun `given date 05_05_1998, then getRawMonth, expected 5`() {
        val expected = 5
        val actual = date.getRawMonth()
        Assert.assertEquals(expected, actual)
    }

    @Test
    fun `given date 05_05_1998, then getRawYear, expected 1998`() {
        val expected = 1998
        val actual = date.getRawYear()
        Assert.assertEquals(expected, actual)
    }

    @Test
    fun `given an afternoon timestamp, gallery day boundaries are calculated, expected local midnight through the last millisecond`() {
        // Given
        val day = Calendar.getInstance().apply {
            clear()
            set(2024, Calendar.APRIL, 10, 15, 42)
        }

        // When
        val (start, end) = day.time.getDayRange()

        // Then
        day.set(Calendar.HOUR_OF_DAY, 0)
        day.set(Calendar.MINUTE, 0)
        Assert.assertEquals(day.time, start)
        day.add(Calendar.DAY_OF_MONTH, 1)
        day.add(Calendar.MILLISECOND, -1)
        Assert.assertEquals(day.time, end)
    }

    @Test
    fun `given a calendar date, a custom display format is written and parsed, expected original calendar date retained`() {
        // Given
        val date = "2024-04-10".toDate()

        // When
        val formatted = date.format("dd/MM/yyyy")
        val parsed = formatted.toDate("dd/MM/yyyy")

        // Then
        Assert.assertEquals("10/04/2024", formatted)
        Assert.assertEquals(date, parsed)
    }

    @Test
    fun `given an invalid date format pattern, formatting is requested, expected empty display text`() {
        // Given
        val invalidPattern = "yyyy-Q"

        // When
        val formatted = date.format(invalidPattern)

        // Then
        Assert.assertEquals("", formatted)
    }
}
