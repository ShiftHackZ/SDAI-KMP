package com.shifthackz.aisdv1.presentation.generation.img2img

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.generation.preview.GenerationPreviewTheme
import com.shifthackz.aisdv1.presentation.generation.preview.rememberGenerationPreviewBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises production inpaint gestures across mask drawing, clipping and viewport changes.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h740dp")
class ImageInPaintCanvasTest {
    @get:Rule
    val compose = createComposeRule()

    private val strokes = mutableListOf<InPaintStroke>()

    @Test
    fun `given the drawing canvas uses a zoomed image, the user draws across the center, expected stroke coordinates in the unscaled canvas`() {
        // Given
        renderDrawCanvas(zoom = 2f)

        // When
        compose.onNodeWithTag("mask-canvas").performTouchInput {
            swipe(
                start = Offset(width * 0.25f, center.y),
                end = Offset(width * 0.75f, center.y),
                durationMillis = 350,
            )
        }

        // Then
        compose.runOnIdle {
            val stroke = strokes.single()
            assertEquals(32, stroke.brushSize)
            assertEquals(stroke.canvasWidth, stroke.canvasHeight)
            assertTrue(stroke.points.size > 1)
            assertTrue(stroke.points.first().x > stroke.canvasWidth * 0.25f)
            assertTrue(stroke.points.last().x < stroke.canvasWidth * 0.75f)
            assertTrue(stroke.points.all { it.y in stroke.canvasHeight * 0.49f..stroke.canvasHeight * 0.51f })
        }
    }

    @Test
    fun `given the mask canvas has a translated viewport, a drag reaches outside image coordinates, expected every stored point clipped to the source`() {
        // Given
        renderDrawCanvas(zoom = 1f, pan = Offset(100f, 100f))

        // When
        compose.onNodeWithTag("mask-canvas").performTouchInput {
            swipe(start = Offset(12f, 12f), end = center, durationMillis = 400)
        }

        // Then
        compose.runOnIdle {
            val stroke = strokes.single()
            assertTrue(stroke.points.any { it.x == 0f && it.y == 0f })
            assertTrue(stroke.points.all { it.x >= 0f && it.x < stroke.canvasWidth })
            assertTrue(stroke.points.all { it.y >= 0f && it.y < stroke.canvasHeight })
        }
    }

    @Test
    fun `given inpaint is in transform mode, a two finger pinch expands the image, expected zoom change without a mask stroke`() {
        // Given
        var zoom by mutableFloatStateOf(1f)
        var pan by mutableStateOf(Offset.Zero)
        val changes = mutableListOf<Float>()
        compose.setContent {
            GenerationPreviewTheme {
                ImageInPaintCanvas(
                    modifier = Modifier.width(240.dp).testTag("mask-canvas"),
                    image = rememberGenerationPreviewBitmap(),
                    state = ImageInPaintState(),
                    drawEnabled = false,
                    zoom = zoom,
                    pan = pan,
                    transformEnabled = true,
                    onZoomChange = {
                        zoom = it
                        changes.add(it)
                    },
                    onPanChange = { pan = it },
                    onStrokeDrawn = { strokes.add(it) },
                )
            }
        }

        // When
        compose.onNodeWithTag("mask-canvas").performTouchInput {
            pinch(
                start0 = Offset(width * 0.4f, center.y),
                end0 = Offset(width * 0.1f, center.y),
                start1 = Offset(width * 0.6f, center.y),
                end1 = Offset(width * 0.9f, center.y),
                durationMillis = 400,
            )
        }

        // Then
        compose.runOnIdle {
            assertFalse(changes.isEmpty())
            assertTrue(changes.any { it > 1f })
            assertTrue(changes.all { it in 1f..5f })
            assertTrue(strokes.isEmpty())
        }
    }

    /**
     * Shows the real draw area at a known size with an optional zoomed or translated viewport.
     *
     * @param zoom Active viewport scale.
     * @param pan Applied viewport translation in pixels.
     * @author Dmitriy Moroz
     */
    private fun renderDrawCanvas(zoom: Float, pan: Offset = Offset.Zero) {
        compose.setContent {
            GenerationPreviewTheme {
                ImageInPaintCanvas(
                    modifier = Modifier.width(240.dp).testTag("mask-canvas"),
                    image = rememberGenerationPreviewBitmap(),
                    state = ImageInPaintState(brushSize = 32),
                    zoom = zoom,
                    pan = pan,
                    onStrokeDrawn = { strokes.add(it) },
                )
            }
        }
    }
}
