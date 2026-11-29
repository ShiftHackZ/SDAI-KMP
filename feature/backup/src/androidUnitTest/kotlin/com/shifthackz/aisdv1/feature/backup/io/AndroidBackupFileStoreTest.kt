package com.shifthackz.aisdv1.feature.backup.io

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
import android.provider.OpenableColumns
import java.io.File
import java.util.UUID
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/**
 * Checks Android backup document references, display metadata and byte transport.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class AndroidBackupFileStoreTest {
    private val app = RuntimeEnvironment.getApplication()
    private val store = AndroidBackupFileStore(app)

    @Test
    fun `given an app private backup filename contains spaces, a document reference is generated and resolved, expected exact path round trip`() {
        // Given
        val path = store.root / "Selected gallery backup.sdaibackup"

        // When
        val reference = store.documentReference(path)
        val restored = store.documentPath(reference)

        // Then
        assertEquals(app.filesDir.resolve("backup").absolutePath.toPath(), store.root)
        assertTrue(reference.contains("Selected%20gallery%20backup"))
        assertEquals(path, restored)
        assertEquals(path.toString(), store.documentLocation(reference))
    }

    @Test
    fun `given a selected provider document is passed to private staging resolution, it is opened, expected content reference rejected as a local path`() {
        // Given
        val selected = "content://backup.example.test/document/archive"

        // When
        val failure =
            assertThrows(IllegalArgumentException::class.java) { store.documentPath(selected) }

        // Then
        assertEquals("Not a private backup document", failure.message)
    }

    @Test
    fun `given a backup document provider supplies its display name, picker metadata is read, expected filename and closed cursor`() {
        // Given
        val cursor = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME)).apply {
            addRow(arrayOf("Gallery on device.sdaibackup"))
        }
        val provider = DocumentNameProvider(cursor)
        ShadowContentResolver.registerProviderInternal("backup.example.test", provider)

        // When
        val result = store.documentName("content://backup.example.test/document/archive")

        // Then
        assertEquals("Gallery on device.sdaibackup", result)
        assertTrue(cursor.isClosed)
    }

    @Test
    fun `given a selected backup provider does not return a metadata row, its display name is requested, expected default filename`() {
        // Given
        val cursor = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME))
        ShadowContentResolver.registerProviderInternal(
            "backup.example.test",
            DocumentNameProvider(cursor)
        )

        // When
        val result = store.documentName("content://backup.example.test/document/archive")

        // Then
        assertEquals("SDAI.sdaibackup", result)
        assertTrue(cursor.isClosed)
    }

    @Test
    fun `given an Android backup is selected from primary storage, its location is shown, expected decoded Downloads path`() {
        // Given
        val authority = "com.android.externalstorage.documents"
        val name = "${app.packageName}.TestStorageDocuments"
        val pm = shadowOf(app.packageManager)
        pm.addOrUpdateProvider(ProviderInfo().apply {
            this.authority = authority
            this.name = name
            packageName = app.packageName
            exported = true
        })
        pm.addIntentFilterForProvider(
            ComponentName(app.packageName, name),
            IntentFilter(DocumentsContract.PROVIDER_INTERFACE)
        )
        val document = DocumentsContract.buildDocumentUri(
            authority,
            "primary:Download/SDAI Gallery.sdaibackup"
        )

        // When
        val location = store.documentLocation(document.toString())

        // Then
        assertEquals(
            "${Environment.getExternalStorageDirectory().absolutePath}/Download/SDAI Gallery.sdaibackup",
            location
        )
    }

    @Test
    fun `given a cloud backup has an encoded display reference, location is read for the picker, expected reference without query or fragment`() {
        // Given
        val document = "content://backup.example.test/document/Gallery%20Backup?view=recent#preview"

        // When
        val location = store.documentLocation(document)

        // Then
        assertEquals("content://backup.example.test/document/Gallery Backup", location)
    }

    @Test
    fun `given an export destination already contains an archive, a replacement is written and read, expected old bytes fully replaced`() {
        // Given
        val destination = File(app.filesDir, "Selected backup.sdaibackup").apply {
            writeText("Old larger archive bytes")
        }
        val reference = store.documentReference(destination.absolutePath.toPath())

        // When
        store.writeDocument(reference).use { it.writeUtf8("backup") }
        val contents = store.openDocument(reference).use { it.readUtf8() }

        // Then
        assertEquals("backup", contents)
        assertEquals("backup", destination.readText())
        assertTrue(destination.exists())
    }

    @Test
    fun `given two independent backup staging sessions, new identifiers are requested, expected distinct UUIDs`() {
        // Given
        val first = store.newId()

        // When
        val second = store.newId()

        // Then
        assertNotEquals(first, second)
        assertEquals(first, UUID.fromString(first).toString())
        assertEquals(second, UUID.fromString(second).toString())
        assertFalse(first.isBlank())
    }

    /**
     * Supplies only display metadata through Android's document query interface.
     *
     * @param cursor Query result consumed and closed by the production store.
     * @author Dmitriy Moroz
     */
    private class DocumentNameProvider(private val cursor: Cursor) : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor {
            assertEquals(listOf(OpenableColumns.DISPLAY_NAME), projection?.toList())
            return cursor
        }

        override fun getType(uri: Uri): String = "application/octet-stream"
        override fun insert(uri: Uri, values: ContentValues?): Uri? =
            throw UnsupportedOperationException()

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
            throw UnsupportedOperationException()

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = throw UnsupportedOperationException()
    }
}
