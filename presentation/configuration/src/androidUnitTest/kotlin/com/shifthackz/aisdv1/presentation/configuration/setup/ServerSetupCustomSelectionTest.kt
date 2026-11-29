package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.domain.entity.DownloadState
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.configuration.setup.component.mainButtonEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Keeps explicit custom toggles authoritative when saved selections arrive from a late catalog refresh.
 *
 * @param source Active provider whose standard custom switch is changed.
 * @param custom Standard custom identity for this provider.
 *
 * @author Dmitriy Moroz
 */
@RunWith(Parameterized::class)
class ServerSetupCustomSelectionTest(
    private val source: ServerSource,
    private val custom: LocalAiModel
) {
    @Test
    fun `given custom model toggle, user disables saved custom during refresh, expected explicit deselection retained`() {
        // Given
        val saved = custom.copy(selected = true)
        val initial = ServerSetupState(mode = source).withCatalogResult(
            custom.type,
            listOf(saved),
            LocalCatalogStatus.READY
        )

        // When
        val refreshed = initial.withAllowCustomModel(false)
            .withCatalogResult(custom.type, listOf(saved), LocalCatalogStatus.READY)

        // Then
        assertEquals(false, refreshed.catalogModels(custom.type).single().selected)
    }

    @Test
    fun `given custom model toggle, user enables custom during refresh, expected explicit custom choice retained`() {
        // Given
        val initial = ServerSetupState(mode = source).withCatalogResult(
            custom.type,
            listOf(custom),
            LocalCatalogStatus.READY
        )

        // When
        val refreshed = initial.withAllowCustomModel(true)
            .withCatalogResult(custom.type, listOf(custom), LocalCatalogStatus.READY)

        // Then
        assertEquals(true, refreshed.catalogModels(custom.type).single().selected)
    }

    @Test
    fun `given custom model enabled, user selects undownloaded catalog model, expected setup disabled`() {
        // Given
        val catalog = custom.copy(id = "catalog-model", selected = false, downloaded = false)
        val initial = ServerSetupState(mode = source, step = ServerSetupState.Step.CONFIGURE)
            .withCatalogResult(custom.type, listOf(custom, catalog), LocalCatalogStatus.READY)
            .withAllowCustomModel(true)

        // When
        val selected = initial.withSelectedLocalModel(
            initial.catalogModels(custom.type).first { it.id == catalog.id })

        // Then
        assertEquals(true, selected.localCustomModel)
        assertEquals(
            true,
            selected.catalogModels(custom.type).first { it.id == catalog.id }.selected
        )
        assertEquals(false, selected.mainButtonEnabled)
    }

    @Test
    fun `given custom model enabled, user selects downloaded catalog model, expected setup enabled`() {
        // Given
        val catalog = custom.copy(id = "catalog-model", selected = false, downloaded = true)
        val initial = ServerSetupState(mode = source, step = ServerSetupState.Step.CONFIGURE)
            .withCatalogResult(custom.type, listOf(custom, catalog), LocalCatalogStatus.READY)
            .withAllowCustomModel(true)

        // When
        val selected = initial.withSelectedLocalModel(
            initial.catalogModels(custom.type).first { it.id == catalog.id })

        // Then
        assertEquals(true, selected.mainButtonEnabled)
    }

    @Test
    fun `given custom model enabled, user selects custom entry, expected setup enabled without catalog download`() {
        // Given
        val initial = ServerSetupState(mode = source, step = ServerSetupState.Step.CONFIGURE)
            .withCatalogResult(
                custom.type,
                listOf(custom.copy(downloaded = false)),
                LocalCatalogStatus.READY
            )

        // When
        val selected = initial.withAllowCustomModel(true)

        // Then
        assertEquals(true, selected.mainButtonEnabled)
    }

    @Test
    fun `given custom model disabled, no model is selected, expected setup disabled`() {
        // Given
        val initial = ServerSetupState(mode = source, step = ServerSetupState.Step.CONFIGURE)
            .withCatalogResult(custom.type, listOf(custom), LocalCatalogStatus.READY)
            .withAllowCustomModel(true)

        // When
        val selected = initial.withAllowCustomModel(false)

        // Then
        assertEquals(false, selected.mainButtonEnabled)
    }

    @Test
    fun `given each custom model form has an old path error, the user replaces the active path, expected only the active error cleared`() {
        // Given
        val error = ServerSetupState.ValidationError.EmptyField
        val initial = ServerSetupState(
            mode = source,
            localMnnCustomModelPath = "/models/MNN",
            localOnnxCustomModelPath = "/models/ONNX",
            localMediaPipeCustomModelPath = "/models/MediaPipe",
            localSdxlCustomModelPath = "/models/SDXL",
            localCustomMnnPathValidationError = error,
            localCustomOnnxPathValidationError = error,
            localCustomMediaPipePathValidationError = error,
            localCustomSdxlPathValidationError = error,
        )
        val unrelated = catalogs().map { it[0] as ServerSource }.filter { it != source }
        val replacement = "/storage/Download/Selected model"

        // When
        val updated = initial.withLocalCustomModelPath(replacement)

        // Then
        assertEquals(error, initial.localCustomModelPathValidationError)
        assertEquals(replacement, updated.localCustomModelPath)
        assertNull(updated.localCustomModelPathValidationError)
        unrelated.forEach {
            assertEquals(
                initial.copy(mode = it).localCustomModelPath,
                updated.copy(mode = it).localCustomModelPath
            )
            assertEquals(error, updated.copy(mode = it).localCustomModelPathValidationError)
        }
    }

    @Test
    fun `given a local catalog row is downloading, its provider receives a progress update while a remote form is open, expected progress retained only for its owner`() {
        // Given
        val catalog = custom.copy(id = "catalog-model", selected = false, downloaded = false)
        val settings = ServerSetupState(mode = ServerSource.AUTOMATIC1111).withCatalogResult(
            custom.type,
            listOf(custom, catalog),
            LocalCatalogStatus.READY,
        )
        val row = settings.catalogModels(custom.type).first { it.id == catalog.id }

        // When
        val updated = settings.withUpdatedLocalModel(
            row.copy(downloadState = DownloadState.Downloading(45)),
            type = custom.type,
        )

        // Then
        assertTrue(updated.localModels.isEmpty())
        assertEquals(setOf(row.id), updated.localCatalogActiveDownloads.getValue(custom.type))
        assertEquals(
            DownloadState.Downloading(45),
            updated.copy(mode = source).localModels.first { it.id == row.id }.downloadState,
        )
    }

    @Test
    fun `given a selected downloaded model was removed, its captured owner updates, expected row deselected and catalog remembers removal`() {
        // Given
        val catalog = custom.copy(id = "catalog-model", selected = true, downloaded = true)
        val initial = ServerSetupState(mode = source).withCatalogResult(
            custom.type,
            listOf(custom, catalog),
            LocalCatalogStatus.READY,
        )
        val row = initial.catalogModels(custom.type).first { it.id == catalog.id }
        val confirmation = ServerSetupState.Modal.DeleteLocalModelConfirm(row, custom.type)

        // When
        val deleted = initial.copy(mode = ServerSource.AUTOMATIC1111, modal = confirmation)
            .withDeletedLocalModel(row, custom.type)

        // Then
        val updated = deleted.catalogModels(custom.type).first { it.id == row.id }
        assertFalse(updated.downloaded)
        assertFalse(updated.selected)
        assertEquals(setOf(row.id), deleted.localCatalogDeletedModelIds.getValue(custom.type))
        assertTrue(deleted.localCatalogSelectionOverrides.containsKey(custom.type))
        assertNull(deleted.localCatalogSelectionOverrides[custom.type])
        assertEquals(ServerSetupState.Modal.None, deleted.modal)
    }

    @Test
    fun `given a stale setup picker offers a row absent from the active catalog, selection is attempted, expected current choice preserved`() {
        // Given
        val initial = ServerSetupState(mode = source).withCatalogResult(
            custom.type,
            listOf(custom.copy(selected = true)),
            LocalCatalogStatus.READY,
        )
        val stale = initial.catalogModels(custom.type).single().copy(id = "removed-model")

        // When
        val selected = initial.withSelectedLocalModel(stale)

        // Then
        assertSame(initial, selected)
        assertTrue(selected.localModels.single().selected)
    }

    companion object {
        /**
         * Selects provider forms that expose the shared standard custom-model switch.
         *
         * @author Dmitriy Moroz
         */
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun catalogs(): List<Array<Any>> = listOf(
            arrayOf(ServerSource.LOCAL_MNN, LocalAiModel.CustomMnn),
            arrayOf(ServerSource.LOCAL_MICROSOFT_ONNX, LocalAiModel.CustomOnnx),
            arrayOf(ServerSource.LOCAL_GOOGLE_MEDIA_PIPE, LocalAiModel.CustomMediaPipe),
            arrayOf(ServerSource.LOCAL_STABLE_DIFFUSION_CPP, LocalAiModel.CustomSdxl)
        )
    }
}
