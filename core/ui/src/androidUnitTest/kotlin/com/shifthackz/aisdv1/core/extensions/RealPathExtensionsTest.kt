package com.shifthackz.aisdv1.core.extensions

import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.IntentFilter
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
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

    @Test
    fun `given the Android picker selects a folder on primary storage, its document URI resolves, expected path under primary storage`() {
        // Given
        val authority = "com.android.externalstorage.documents"
        declareDocumentsProvider(authority)
        val uri = DocumentsContract.buildDocumentUri(authority, "primary:Download/SDAI")

        // When
        val path = getRealPath(application, uri)

        // Then
        assertEquals("${Environment.getExternalStorageDirectory()}/Download/SDAI", path)
    }

    @Test
    fun `given the picker selects a folder on a removable volume, its document URI resolves, expected removable volume path`() {
        // Given
        val authority = "com.android.externalstorage.documents"
        declareDocumentsProvider(authority)
        val uri = DocumentsContract.buildDocumentUri(authority, "0A12-0B34:Models")

        // When
        val path = getRealPath(application, uri)

        // Then
        assertEquals("/storage/0A12-0B34/Models", path)
    }

    @Test
    fun `given the Downloads picker returns a numeric document ID, its URI is resolved, expected matching public download queried`() {
        // Given
        val authority = "com.android.providers.downloads.documents"
        declareDocumentsProvider(authority)
        val uri = DocumentsContract.buildDocumentUri(authority, "27")
        val file = files.newFile("export.png")
        val cursor = MatrixCursor(arrayOf("_data")).apply { addRow(arrayOf(file.path)) }
        val provider = FixtureProvider(cursor)
        ShadowContentResolver.registerProviderInternal("downloads", provider)

        // When
        val path = getRealPath(application, uri)

        // Then
        assertEquals(file.path, path)
        assertEquals(Uri.parse("content://downloads/public_downloads/27"), provider.lastUri)
        assertTrue(cursor.isClosed)
    }

    @Test
    fun `given the Media picker provides image video and audio documents, their URIs are resolved, expected lookup through the matching collection`() {
        // Given
        val authority = "com.android.providers.media.documents"
        declareDocumentsProvider(authority)
        val volumeCollections = mapOf(
            "image" to MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            "video" to MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            "audio" to MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        )

        // When
        val queries = volumeCollections.map { (kind, collection) ->
            val resultFile = files.newFile(kind)
            val cursor = MatrixCursor(arrayOf("_data")).apply { addRow(arrayOf(resultFile.path)) }
            val provider = FixtureProvider(cursor)
            ShadowContentResolver.registerProviderInternal(collection.authority, provider)
            val path =
                getRealPath(application, DocumentsContract.buildDocumentUri(authority, "$kind:18"))
            Triple(resultFile.path to path, provider.lastUri, provider.lastSelection)
        }

        // Then
        assertTrue(queries.all { (paths) -> paths.first == paths.second })
        assertEquals(volumeCollections.values.toList(), queries.map { it.second })
        assertEquals(List(3) { "_id=?" to listOf("18") }, queries.map { it.third })
    }

    @Test
    fun `given Google Photos provides a cloud item without a local cursor, the URI is resolved, expected provider item identifier`() {
        // Given
        val uri = Uri.parse("content://com.google.android.apps.photos.content/photo/cloud-image")

        // When
        val result = getRealPath(application, uri)

        // Then
        assertEquals("cloud-image", result)
    }

    /**
     * Declares the same document intent filter used by Android's picker providers.
     *
     * @param authority Document provider selected by the URI.
     * @author Dmitriy Moroz
     */
    private fun declareDocumentsProvider(authority: String) {
        val pm = shadowOf(application.packageManager)
        val name = "${application.packageName}.FixtureDocumentsProvider"
        val component = ComponentName(application.packageName, name)
        pm.addOrUpdateProvider(ProviderInfo().apply {
            this.authority = authority
            packageName = application.packageName
            this.name = name
            exported = true
        })
        pm.addIntentFilterForProvider(component, IntentFilter(DocumentsContract.PROVIDER_INTERFACE))
    }
}

/**
 * Returns a controlled Android cursor through the normal content-provider query interface.
 *
 * @param cursor Gallery projection returned by the provider, owned by the querying caller.
 * @author Dmitriy Moroz
 */
private class FixtureProvider(private val cursor: Cursor) : ContentProvider() {
    var lastUri: Uri? = null
        private set
    var lastSelection: Pair<String?, List<String>?>? = null
        private set

    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        lastUri = uri
        lastSelection = selection to selectionArgs?.toList()
        return cursor
    }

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
