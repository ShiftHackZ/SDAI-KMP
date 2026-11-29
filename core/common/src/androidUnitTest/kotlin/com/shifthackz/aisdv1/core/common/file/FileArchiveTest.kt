package com.shifthackz.aisdv1.core.common.file

import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Exercises ZIP export and extraction with actual files in an isolated directory.
 *
 * @author Dmitriy Moroz
 */
class FileArchiveTest {
    @get:Rule
    val files = TemporaryFolder()

    @Test
    fun `given gallery export files, an archive is written with small chunks, expected exact bytes under each file name`() {
        // Given
        val source = files.newFolder("export")
        val original =
            source.resolve("generation.png").apply { writeBytes(ByteArray(3000) { it.toByte() }) }
        val description =
            source.resolve("parameters.txt").apply { writeText("Steps: 20\nSeed: 17") }
        val archive = files.root.resolve("generation.zip")

        // When
        archive.writeFilesToZip(listOf(original, description), bufferSize = 17)

        // Then
        ZipFile(archive).use { zip ->
            assertEquals(
                listOf(original.name, description.name),
                zip.entries().asSequence().map { it.name }.toList()
            )
            assertArrayEquals(
                original.readBytes(),
                zip.getInputStream(zip.getEntry(original.name)).use { it.readBytes() })
            assertEquals(
                description.readText(),
                zip.getInputStream(zip.getEntry(description.name)).bufferedReader()
                    .use { it.readText() })
        }
    }

    @Test
    fun `given a model archive with a directory and a multi chunk file, it is unpacked, expected directory and complete original bytes`() {
        // Given
        val archive = files.root.resolve("model.zip")
        val weights = ByteArray(24_000) { (it % 137).toByte() }
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("unet/"))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("unet/weights.bin"))
            zip.write(weights)
        }

        // When
        archive.unzip()

        // Then
        assertTrue(files.root.resolve("unet").isDirectory)
        assertArrayEquals(weights, files.root.resolve("unet/weights.bin").readBytes())
    }

    @Test
    fun `given a downloaded file without a zip extension, unpack is requested, expected original file alone retained`() {
        // Given
        val ordinaryFile = files.newFile("model.bin").apply { writeText("Uncompressed bytes") }

        // When
        ordinaryFile.unzip()

        // Then
        assertEquals("Uncompressed bytes", ordinaryFile.readText())
        assertEquals(listOf(ordinaryFile), files.root.listFiles()?.toList())
    }
}
