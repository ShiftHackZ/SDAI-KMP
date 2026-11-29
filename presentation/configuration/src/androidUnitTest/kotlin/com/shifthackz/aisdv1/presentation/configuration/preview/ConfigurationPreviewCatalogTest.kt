package com.shifthackz.aisdv1.presentation.configuration.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.ServerSourceType
import com.shifthackz.aisdv1.presentation.configuration.loader.ConfigurationLoaderState
import com.shifthackz.aisdv1.presentation.configuration.setup.LocalCatalogStatus
import com.shifthackz.aisdv1.presentation.configuration.setup.OpenAiOAuthSetupPhase
import com.shifthackz.aisdv1.presentation.configuration.setup.openAiOAuthPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks that the setup preview picker still describes the provider matrix and recovery states.
 *
 * @author Dmitriy Moroz
 */
class ConfigurationPreviewCatalogTest {
    @Test
    fun `given setup preview catalogs, provider forms and picker examples are listed, expected all permitted providers represented`() {
        // Given
        val source = SourceSetupPreviewParameterProvider()
        val remote = RemoteSetupPreviewParameterProvider()
        val local = LocalSetupPreviewParameterProvider()

        // When
        val sourceCases = source.namedCases()
        val remoteCases = remote.namedCases()
        val localCases = local.namedCases()

        // Then
        val androidProviders = ServerSource.entries.filter {
            Platform.ANDROID in it.allowedPlatforms && BuildType.FULL in it.allowedInBuilds
        }
        assertEquals(
            androidProviders,
            sourceCases.filter { it.name.startsWith("Selected · ") }.map { it.state.mode }
        )
        assertEquals(
            androidProviders.filter { it.type != ServerSourceType.LOCAL },
            remoteCases.filter { it.name.startsWith("Form · ") }.map { it.state.mode }
        )
        assertEquals(
            ServerSource.entries.filter { it.type == ServerSourceType.LOCAL },
            localCases.filter { it.name.startsWith("Catalog · ") }.map { it.state.mode }
        )
    }

    @Test
    fun `given remote setup previews, authentication examples are inspected, expected all device grant phases and storage failures`() {
        // Given
        val provider = RemoteSetupPreviewParameterProvider()

        // When
        val states = provider.namedCases().map { it.state }
        val oauthStates = states.filter { it.mode == ServerSource.OPEN_AI_OAUTH }

        // Then
        assertEquals(
            OpenAiOAuthSetupPhase.entries.toSet(),
            oauthStates.map { it.openAiOAuthPhase }.toSet()
        )
        assertEquals(
            AuthorizationStorageFailure.Reason.entries.toSet(),
            states.mapNotNull { it.authorizationStorageFailure }.toSet()
        )
        assertTrue(states.any { it.isAuthorizationStorageBusy })
        assertTrue(states.any { it.isAuthorizationResetConfirmationVisible })
    }

    @Test
    fun `given local model setup previews, refresh failures are inspected, expected both empty and retained offline catalogs`() {
        // Given
        val provider = LocalSetupPreviewParameterProvider()

        // When
        val failed = provider.namedCases().map { it.state }.filter {
            it.localCatalogStatuses[LocalAiModel.Type.Mnn] == LocalCatalogStatus.ERROR
        }

        // Then
        assertTrue(failed.any { it.localMnnModels.isEmpty() })
        assertTrue(failed.any { state -> state.localMnnModels.any { it.downloaded } })
    }

    @Test
    fun `given startup loader previews, phase list is read, expected one labeled example per startup state`() {
        // Given
        val provider = ConfigurationLoaderPreviewParameterProvider()

        // When
        val cases = provider.values.toList()

        // Then
        assertEquals(
            ConfigurationLoaderState.Status.entries.map { ConfigurationLoaderState(it) },
            cases
        )
        assertEquals(
            ConfigurationLoaderState.Status.entries.map { it.name },
            cases.indices.map { provider.getDisplayName(it) })
    }

    /**
     * Reads fixed wizard fixtures and checks their preview picker names.
     *
     * @author Dmitriy Moroz
     */
    private fun PreviewParameterProvider<ServerSetupPreviewCase>.namedCases(): List<ServerSetupPreviewCase> {
        val cases = values.toList()
        val names = cases.map { it.name }
        assertEquals(names, names.distinct())
        assertEquals(names, cases.indices.map { getDisplayName(it) })
        return cases
    }
}
