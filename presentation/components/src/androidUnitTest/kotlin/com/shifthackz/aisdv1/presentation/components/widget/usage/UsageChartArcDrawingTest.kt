package com.shifthackz.aisdv1.presentation.components.widget.usage

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.model.UsageCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.graphics.Color as AndroidColor

/**
 * Checks actual pixels painted by the shared usage ring renderer.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsageChartArcDrawingTest {
    @Test
    fun `given a flat half ring usage segment, the canvas draws it, expected the exact category tint inside only the occupied half`() {
        // Given
        val arc = UsageChartArc(UsageCategory.CACHE, -90f, 180f, 20.dp, Color.Blue)

        // When
        val bitmap = drawArc(arc, shouldShowGlass = false)

        // Then
        try {
            assertEquals(AndroidColor.BLUE, bitmap.getPixel(168, 96))
            assertEquals(AndroidColor.TRANSPARENT, bitmap.getPixel(24, 96))
            assertEquals(AndroidColor.TRANSPARENT, bitmap.getPixel(96, 96))
            assertEquals(AndroidColor.TRANSPARENT, bitmap.getPixel(184, 96))
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `given a translucent glass ring segment, the shared renderer applies highlights, expected near and far edges shaded inside the ring`() {
        // Given
        val arc =
            UsageChartArc(UsageCategory.CACHE, -90f, 180f, 20.dp, Color.Blue.copy(alpha = 0.6f))

        // When
        val bitmap = drawArc(arc, shouldShowGlass = true)

        // Then
        try {
            val middle = bitmap.getPixel(168, 96)
            val innerEdge = bitmap.getPixel(158, 96)
            val outerEdge = bitmap.getPixel(177, 96)
            assertTrue(AndroidColor.alpha(middle) in 140..165)
            assertTrue(AndroidColor.red(innerEdge) > AndroidColor.red(middle))
            assertTrue(AndroidColor.red(outerEdge) > AndroidColor.red(middle))
            assertEquals(AndroidColor.TRANSPARENT, bitmap.getPixel(156, 96))
            assertEquals(AndroidColor.TRANSPARENT, bitmap.getPixel(180, 96))
            assertEquals(AndroidColor.TRANSPARENT, bitmap.getPixel(96, 96))
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Paints an arc through Compose's shared draw scope into a transparent Android bitmap.
     *
     * @param arc Segment rendered around the nominal 72-pixel-radius ring.
     * @param shouldShowGlass Enables the shared translucent finish.
     *
     * @author Dmitriy Moroz
     */
    private fun drawArc(arc: UsageChartArc, shouldShowGlass: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(bitmap.asImageBitmap()),
            size = Size(192f, 192f),
        ) {
            drawUsageChartArc(arc, Offset(24f, 24f), Size(144f, 144f), shouldShowGlass)
        }
        return bitmap
    }
}
