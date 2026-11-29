package com.shifthackz.aisdv1.presentation.components.widget.image

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Exercises the real zoom and pan gesture handler used by gallery and generation previews.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w480dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ZoomableImageTest {
    @get:Rule
    val compose = createComposeRule()

    private val source by lazy { mutableStateOf(ZoomableImageSource.Bitmap(ImageBitmap(120, 72))) }
    private val scales = mutableListOf<Float>()

    @Test
    fun `given a fitted gallery image at its initial scale, a wide pinch is performed, expected zoom clamped to the configured maximum`() {
        // Given
        val maximum = 1.6f
        render(maxScale = maximum)

        // When
        pinchImage(startRadius = 25f, endRadius = 95f)

        // Then
        compose.runOnIdle {
            assertEquals(1f, scales.first(), 0f)
            assertEquals(maximum, scales.last(), 0.001f)
            assertTrue(scales.all { it in 1f..maximum })
        }
    }

    @Test
    fun `given a gallery image is zoomed, the user pinches inward, expected scale returns only as far as the minimum`() {
        // Given
        render(maxScale = 1.6f)
        pinchImage(startRadius = 25f, endRadius = 90f)

        // When
        pinchImage(startRadius = 90f, endRadius = 20f)

        // Then
        compose.runOnIdle {
            assertEquals(1f, scales.last(), 0.001f)
            assertTrue(scales.any { it > 1f })
            assertTrue(scales.all { it >= 1f })
        }
    }

    @Test
    fun `given a gallery image at minimum zoom, a single finger swipes, expected no image transform reported`() {
        // Given
        render()

        // When
        compose.onNodeWithTag(IMAGE).performTouchInput { swipeLeft() }

        // Then
        compose.runOnIdle { assertEquals(listOf(1f), scales) }
    }

    @Test
    fun `given a zoomed gallery image, a single finger pans across it, expected the current scale remains stable`() {
        // Given
        render(maxScale = 1.6f)
        pinchImage(startRadius = 20f, endRadius = 90f)
        val countBeforePan = compose.runOnIdle { scales.size }

        // When
        compose.onNodeWithTag(IMAGE).performTouchInput { swipeLeft() }

        // Then
        compose.runOnIdle {
            assertTrue(scales.size > countBeforePan)
            assertEquals(1.6f, scales.last(), 0.001f)
        }
    }

    @Test
    fun `given a zoomed gallery image, a different source replaces it, expected default zoom reported for the new image`() {
        // Given
        render(maxScale = 1.6f)
        pinchImage(startRadius = 25f, endRadius = 90f)

        // When
        compose.runOnIdle { source.value = ZoomableImageSource.Bitmap(ImageBitmap(80, 128)) }

        // Then
        compose.runOnIdle {
            assertEquals(1f, scales.last(), 0f)
            assertTrue(scales.any { it > 1f })
        }
    }

    @Test
    fun `given a result image disables transform gestures, the user pinches its surface, expected no scale change`() {
        // Given
        render(areGesturesEnabled = false)

        // When
        pinchImage(startRadius = 25f, endRadius = 90f)

        // Then
        compose.runOnIdle { assertEquals(listOf(1f), scales) }
    }

    /**
     * Mounts a bounded production image surface and records its reported scale.
     *
     * @param maxScale Upper bound for pinch gestures.
     * @param areGesturesEnabled Whether the image can handle pointer transforms.
     *
     * @author Dmitriy Moroz
     */
    private fun render(maxScale: Float = 6f, areGesturesEnabled: Boolean = true) {
        compose.setContent {
            MaterialTheme {
                ZoomableImage(
                    modifier = Modifier.size(240.dp).testTag(IMAGE),
                    source = source.value,
                    fitToWidth = true,
                    maxScale = maxScale,
                    gesturesEnabled = areGesturesEnabled,
                    onScaleChange = { scales += it },
                )
            }
        }
    }

    /**
     * Moves two real touch pointers horizontally around the viewport center.
     *
     * @param startRadius Starting distance of each pointer from center.
     * @param endRadius Ending distance of each pointer from center.
     *
     * @author Dmitriy Moroz
     */
    private fun pinchImage(startRadius: Float, endRadius: Float) {
        compose.onNodeWithTag(IMAGE).performTouchInput {
            pinch(
                start0 = center - Offset(startRadius, 0f),
                end0 = center - Offset(endRadius, 0f),
                start1 = center + Offset(startRadius, 0f),
                end1 = center + Offset(endRadius, 0f),
            )
        }
    }

    private companion object {
        const val IMAGE = "zoom-viewport"
    }
}
