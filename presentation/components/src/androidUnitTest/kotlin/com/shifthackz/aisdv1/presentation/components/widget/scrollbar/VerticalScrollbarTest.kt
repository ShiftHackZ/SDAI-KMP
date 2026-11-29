package com.shifthackz.aisdv1.presentation.components.widget.scrollbar

import android.R
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Checks rendered scroll thumbs through the app's production Compose modifiers.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w480dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerticalScrollbarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `given a tall scrollable column under the toolbar, user swipes upward, expected thumb advances inside inset track`() {
        // Given
        render {
            val scroll = rememberScrollState()
            Column(
                viewport()
                    .verticalScrollbar(scroll, topInset = 30.dp)
                    .verticalScroll(scroll)
            ) {
                Spacer(Modifier.height(900.dp))
            }
        }
        val initial = checkNotNull(thumbRows())

        // When
        compose.onNodeWithTag(VIEWPORT).performTouchInput { swipeUp() }

        // Then
        val moved = checkNotNull(thumbRows())
        assertTrue(initial.first >= 30)
        assertTrue(moved.first > initial.first)
    }

    @Test
    fun `given content is shorter than the scroll track, the column is drawn, expected no scroll thumb`() {
        // Given
        val height = 20.dp

        // When
        render {
            val scroll = rememberScrollState()
            Column(viewport().verticalScrollbar(scroll).verticalScroll(scroll)) {
                Spacer(Modifier.height(height))
            }
        }

        // Then
        assertNull(thumbRows())
    }

    @Test
    fun `given a scrolling lazy list, user moves from first to last item, expected thumb reaches bottom of the viewport`() {
        // Given
        render {
            val state = rememberLazyListState()
            LazyColumn(state = state, modifier = viewport().verticalScrollbar(state)) {
                items(50) { Spacer(Modifier.height(42.dp)) }
            }
        }
        val initial = checkNotNull(thumbRows())

        // When
        compose.onNodeWithTag(VIEWPORT).performScrollToIndex(49)
        val moved = checkNotNull(thumbRows())

        // Then
        assertTrue(moved.first > initial.last)
        assertTrue(moved.last >= 150)
    }

    @Test
    fun `given a two-column lazy grid, user scrolls past several rows, expected thumb reflects row position rather than item count`() {
        // Given
        render {
            val state = rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = state,
                modifier = viewport().verticalScrollbar(state),
            ) {
                items(40) { Box(Modifier.height(56.dp)) }
            }
        }
        val initial = checkNotNull(thumbRows())

        // When
        compose.onNodeWithTag(VIEWPORT).performScrollToIndex(20)
        val moved = checkNotNull(thumbRows())

        // Then
        assertTrue(moved.first > initial.first)
        assertTrue(moved.first < 100)
        assertTrue(moved.last in 59..144)
    }

    @Test
    fun `given an empty lazy grid, layout completes without rows, expected no fabricated scroll thumb`() {
        // Given
        val columns = GridCells.Fixed(2)

        // When
        render {
            val state = rememberLazyGridState()
            LazyVerticalGrid(
                columns = columns,
                state = state,
                modifier = viewport().verticalScrollbar(state)
            ) {}
        }

        // Then
        assertNull(thumbRows())
    }

    /**
     * Mounts the scrollable surface in a palette with a distinct magenta indicator.
     *
     * @param content Actual list, grid or scroll container carrying the tested modifier.
     * @author Dmitriy Moroz
     */
    private fun render(content: @Composable () -> Unit) {
        compose.setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(primary = Color.Magenta),
                content = content
            )
        }
    }

    /**
     * Applies common viewport dimensions and the capture background used by the test.
     *
     * @author Dmitriy Moroz
     */
    private fun viewport() = Modifier.size(180.dp, 160.dp).background(Color.White).testTag(VIEWPORT)

    /**
     * Finds the painted thumb independently of layout and distinguishes it from the white content.
     *
     * @author Dmitriy Moroz
     */
    private fun thumbRows(): IntRange? {
        val bounds = compose.onNodeWithTag(VIEWPORT).getUnclippedBoundsInRoot()
        return compose.runOnIdle {
            val width = (bounds.right.value - bounds.left.value).roundToInt()
            val height = (bounds.bottom.value - bounds.top.value).roundToInt()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.translate(-bounds.left.value, -bounds.top.value)
                compose.activity.findViewById<View>(R.id.content).draw(canvas)
                val rows = (0 until height).filter { row ->
                    (width - 8 until width).any { column ->
                        val color = Color(bitmap.getPixel(column, row))
                        color.red > 0.8f && color.blue > 0.8f && color.green < 0.58f
                    }
                }
                rows.firstOrNull()?.let { first -> first..rows.last() }
            } finally {
                bitmap.recycle()
            }
        }
    }

    private companion object {
        const val VIEWPORT = "scrollbar-viewport"
    }
}
