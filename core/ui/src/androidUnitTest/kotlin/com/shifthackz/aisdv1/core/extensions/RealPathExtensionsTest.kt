package com.shifthackz.aisdv1.core.extensions

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/**
 * Checks how the Android file picker bridge handles local and content-provider results.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class RealPathExtensionsTest {
    @get:Rule
    val files = TemporaryFolder()

    private val application = RuntimeEnvironment.getApplication()

    @Test
    fun `given a local file with spaces in its name, picker URI is resolved, expected decoded absolute path`() {
        // Given
        val file = files.newFile("saved image.png")

        // When
        val path = getRealPath(application, Uri.fromFile(file))

        // Then
        assertEquals(file.absolutePath, path)
    }

    @Test
    fun `given a content URI with a local path, the content row is read, expected path returned and cursor closed`() {
        // Given
        val file = files.newFile("cached image.png")
        val cursor = MatrixCursor(arrayOf("_data")).apply { addRow(arrayOf(file.absolutePath)) }
        val uri = Uri.parse("content://gallery.fixture/images/4")
        ShadowContentResolver.registerProviderInternal(uri.authority, FixtureProvider(cursor))

        // When
        val path = getRealPath(application, uri)

        // Then
        assertEquals(file.absolutePath, path)
        assertTrue(cursor.isClosed)
    }

    @Test
    fun `given a picker content URI whose row is absent, resolution is attempted, expected no local path and cursor closed`() {
        // Given
        val cursor = MatrixCursor(arrayOf("_data"))
        val uri = Uri.parse("content://gallery.fixture/images/5")
        ShadowContentResolver.registerProviderInternal(uri.authority, FixtureProvider(cursor))

        // When
        val path = getRealPath(application, uri)

        // Then
        assertNull(path)
        assertTrue(cursor.isClosed)
    }

    @Test
    fun `given a remote link, file resolution is attempted, expected no local path`() {
        // Given
        val uri = Uri.parse("https://images.example.com/gallery/4.png")

        // When
        val path = getRealPath(application, uri)

        // Then
        assertNull(path)
    }
}

/**
 * Returns a controlled Android cursor through the normal content-provider query interface.
 *
 * @param cursor Gallery projection returned by the provider, owned by the querying caller.
 * @author Dmitriy Moroz
 */
private class FixtureProvider(private val cursor: Cursor) : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ) = cursor

    override fun getType(uri: Uri) = "image/png"

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int =
        throw UnsupportedOperationException()
}
