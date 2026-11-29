package com.shifthackz.aisdv1.core.imageprocessing

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Exercises the Android PNG codec used by the Base64 image converters.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BitmapConversionTest {
    @Test
    fun `given a bitmap with distinct edge pixels, PNG is Base64 encoded and decoded, expected dimensions and pixels preserved`() {
        // Given
        val source = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.BLUE)
        source.setPixel(15, 11, Color.RED)
        val fallback = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

        // When
        val encoded = BitmapToBase64Converter()(BitmapToBase64Converter.Input(source))
        val decoded =
            Base64ToBitmapConverter(fallback)(Base64ToBitmapConverter.Input(encoded.base64ImageString)).bitmap

        // Then
        try {
            assertNotSame(fallback, decoded)
            assertEquals(16, decoded.width)
            assertEquals(12, decoded.height)
            assertEquals(Color.BLUE, decoded.getPixel(0, 0))
            assertEquals(Color.RED, decoded.getPixel(15, 11))
        } finally {
            source.recycle()
            decoded.recycle()
            if (!fallback.isRecycled) fallback.recycle()
        }
    }

    @Test
    fun `given an undecodable image, the bitmap converter runs, expected supplied fallback reused`() {
        // Given
        val invalidImage = Base64.encodeToString(byteArrayOf(1, 2, 3, 4), Base64.NO_WRAP)
        val fallback = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

        // When
        val result = Base64ToBitmapConverter(fallback)(Base64ToBitmapConverter.Input(invalidImage))

        // Then
        try {
            assertSame(fallback, result.bitmap)
        } finally {
            fallback.recycle()
        }
    }

    @Test
    fun `given wrapped Base64 image bytes, encoding is normalized, expected original bytes without line breaks`() {
        // Given
        val png = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val encoded = try {
            BitmapToBase64Converter()(BitmapToBase64Converter.Input(png)).base64ImageString
        } finally {
            png.recycle()
        }

        // When
        val normalized = Base64EncodingConverter()(Base64EncodingConverter.Input(encoded)).base64

        // Then
        assertTrue(encoded.contains('\n'))
        assertTrue(normalized.none(Char::isWhitespace))
        assertArrayEquals(
            Base64.decode(encoded, Base64.DEFAULT),
            Base64.decode(normalized, Base64.NO_WRAP)
        )
    }

    @Test
    fun `given malformed Base64 image text, normalization fails, expected original input preserved`() {
        // Given
        val malformed = "A"

        // When
        val result = Base64EncodingConverter()(Base64EncodingConverter.Input(malformed))

        // Then
        assertEquals(malformed, result.base64)
    }
}
