package com.shifthackz.aisdv1.presentation.generation.img2img

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.widget.image.OriginalImageBudget
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Exercises image admission and normalization with platform-encoded images through the Android picker conversion.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidImagePickConversionTest {
    @get:Rule
    val files = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val budget = OriginalImageBudget(encodedChars = 1_000_000, maxPixels = 4_000_000)

    @Test
    fun `given a landscape original selected for image editing, the picker normalizes it, expected a square crop centered on the original`() =
        runTest {
            // Given
            val uri = createImage(192, 64)

            // When
            val result = context.imageUriToPickResult(uri, budget)

            // Then
            val image = result.decode()
            try {
                assertEquals(64, image.width)
                assertEquals(64, image.height)
                assertTrue(Color.blue(image.getPixel(8, 32)) > 200)
                assertTrue(Color.red(image.getPixel(8, 32)) < 40)
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given an image picker caller preserves composition, a landscape original is selected, expected source aspect ratio and edge content retained`() =
        runTest {
            // Given
            val uri = createImage(192, 64)

            // When
            val result = context.imageUriToPickResult(uri, budget, shouldCropToSquare = false)

            // Then
            val image = result.decode()
            try {
                assertEquals(192, image.width)
                assertEquals(64, image.height)
                assertTrue(Color.red(image.getPixel(8, 32)) > 200)
                assertTrue(Color.blue(image.getPixel(96, 32)) > 200)
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given a camera original above the pixel limit, the picker decodes it, expected a sampled image within the budget`() =
        runTest {
            // Given
            val uri = createImage(512, 256)
            val sampledBudget = budget.copy(maxPixels = 128L * 64)

            // When
            val result =
                context.imageUriToPickResult(uri, sampledBudget, shouldCropToSquare = false)

            // Then
            val image = result.decode()
            try {
                assertEquals(128, image.width)
                assertEquals(64, image.height)
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given a wide original above the output edge limit, crop is disabled, expected a proportional resize to the maximum edge`() =
        runTest {
            // Given
            val uri = createImage(1920, 960)

            // When
            val result = context.imageUriToPickResult(uri, budget, shouldCropToSquare = false)

            // Then
            val image = result.decode()
            try {
                assertEquals(1536, image.width)
                assertEquals(768, image.height)
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given a wide original with a tall crop, the picker crops and resizes it, expected a square at the maximum edge`() =
        runTest {
            // Given
            val uri = createImage(1800, 1600)

            // When
            val result = context.imageUriToPickResult(uri, budget)

            // Then
            val image = result.decode()
            try {
                assertEquals(1536, image.width)
                assertEquals(1536, image.height)
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given selected content contains no image, the picker checks image bounds, expected a controlled invalid image result`() =
        runTest {
            // Given
            val source = files.newFile("document.txt").apply { writeText("A document") }

            // When
            val result = context.imageUriToPickResult(Uri.fromFile(source), budget)

            // Then
            assertEquals(
                ImageToImagePickResult.Failed(Localization.string("error_invalid")),
                result
            )
        }

    @Test
    fun `given an accepted bitmap exceeds the encoded byte budget, the picker writes output, expected a controlled failure`() =
        runTest {
            // Given
            val uri = createImage(64, 64)

            // When
            val result = context.imageUriToPickResult(uri, budget.copy(encodedChars = 32))

            // Then
            assertEquals(
                ImageToImagePickResult.Failed(Localization.string("error_invalid")),
                result
            )
        }

    /**
     * Creates a lossless original with visible side regions and a different center region.
     *
     * @param width Original image width in pixels.
     * @param height Original image height in pixels.
     * @author Dmitriy Moroz
     */
    private fun createImage(width: Int, height: Int): Uri {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val file = files.newFile("selected.png")
        try {
            bitmap.eraseColor(Color.RED)
            Canvas(bitmap).drawRect(
                width / 3f,
                0f,
                width * 2f / 3f,
                height.toFloat(),
                Paint().apply { color = Color.BLUE },
            )
            file.outputStream()
                .use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return Uri.fromFile(file)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Reads the selected image's emitted JPEG so assertions can inspect actual dimensions and pixels.
     *
     * @author Dmitriy Moroz
     */
    private fun ImageToImagePickResult.decode(): Bitmap {
        check(this is ImageToImagePickResult.Selected) { "Expected selected image, was $this" }
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
    }
}
