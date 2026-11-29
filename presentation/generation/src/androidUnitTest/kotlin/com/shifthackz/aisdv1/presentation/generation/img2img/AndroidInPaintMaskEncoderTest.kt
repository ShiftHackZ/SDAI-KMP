package com.shifthackz.aisdv1.presentation.generation.img2img

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import com.shifthackz.aisdv1.presentation.components.widget.image.OriginalImageBudget
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/**
 * Checks Android mask admission and the raster sent to the image editing provider.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidInPaintMaskEncoderTest {
    private val budget = OriginalImageBudget(encodedChars = 10_000, maxPixels = 128L * 96)

    @Test
    fun `given a stroke on a half size inpaint canvas, the mask is encoded, expected white pixels at scaled coordinates and transparent background`() =
        runTest {
            // Given
            val original = "data:image/png;base64,${originalImage()}"
            val stroke = InPaintStroke(
                points = listOf(
                    InPaintPoint(8f, 16f),
                    InPaintPoint(24f, 16f),
                    InPaintPoint(40f, 16f)
                ),
                brushSize = 6,
                canvasWidth = 64,
                canvasHeight = 48,
            )

            // When
            val encoded = encodeInPaintMaskBase64(original, listOf(stroke), budget)

            // Then
            val bytes = Base64.decode(checkNotNull(encoded), Base64.DEFAULT)
            val mask = checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
            try {
                assertEquals(128, mask.width)
                assertEquals(96, mask.height)
                assertEquals(Color.WHITE, mask.getPixel(48, 32))
                assertEquals(Color.WHITE, mask.getPixel(48, 36))
                assertEquals(Color.TRANSPARENT, mask.getPixel(48, 40))
                assertEquals(Color.TRANSPARENT, mask.getPixel(6, 8))
            } finally {
                mask.recycle()
            }
        }

    @Test
    fun `given an empty inpaint stroke, the mask is encoded, expected a transparent raster with the original dimensions`() =
        runTest {
            // Given
            val original = originalImage()
            val stroke =
                InPaintStroke(emptyList(), brushSize = 6, canvasWidth = 128, canvasHeight = 96)

            // When
            val encoded = encodeInPaintMaskBase64(original, listOf(stroke), budget)

            // Then
            val bytes = Base64.decode(checkNotNull(encoded), Base64.DEFAULT)
            val mask = checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
            try {
                assertEquals(128, mask.width)
                assertEquals(96, mask.height)
                assertEquals(Color.TRANSPARENT, mask.getPixel(64, 48))
            } finally {
                mask.recycle()
            }
        }

    @Test
    fun `given an inpaint original exceeds the encoded character limit, encoding is requested, expected no mask`() =
        runTest {
            // Given
            val original = originalImage()
            val restrictedBudget = budget.copy(encodedChars = original.length - 1)

            // When
            val mask = encodeInPaintMaskBase64(original, emptyList(), restrictedBudget)

            // Then
            assertNull(mask)
        }

    @Test
    fun `given an inpaint original exceeds the pixel limit, encoding is requested, expected no mask allocation`() =
        runTest {
            // Given
            val original = originalImage()
            val restrictedBudget = budget.copy(maxPixels = 128L * 96 - 1)

            // When
            val mask = encodeInPaintMaskBase64(original, emptyList(), restrictedBudget)

            // Then
            assertNull(mask)
        }

    @Test
    fun `given base64 contains non image bytes, mask encoding is requested, expected invalid image rejection`() =
        runTest {
            // Given
            val original =
                Base64.encodeToString("Not a photograph".encodeToByteArray(), Base64.NO_WRAP)

            // When
            val mask = encodeInPaintMaskBase64(original, emptyList(), budget)

            // Then
            assertNull(mask)
        }

    /**
     * Encodes a landscape image through the Android bitmap API used by the picker.
     *
     * @author Dmitriy Moroz
     */
    private fun originalImage(): String {
        val bitmap = Bitmap.createBitmap(128, 96, Bitmap.Config.ARGB_8888)
        return try {
            bitmap.eraseColor(Color.BLUE)
            ByteArrayOutputStream().use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
