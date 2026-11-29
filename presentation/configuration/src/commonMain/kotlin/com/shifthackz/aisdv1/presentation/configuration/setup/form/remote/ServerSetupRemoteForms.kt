package com.shifthackz.aisdv1.presentation.configuration.setup.form.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.presentation.components.widget.input.DropdownTextField
import com.shifthackz.aisdv1.presentation.configuration.setup.component.SetupHelpItem
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupIntent
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupLink
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import com.shifthackz.aisdv1.presentation.configuration.setup.component.SwitchRow
import com.shifthackz.aisdv1.presentation.configuration.setup.component.message
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings

@Composable
internal fun Automatic1111Form(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.automaticFormTitle,
        subtitle = strings.automaticSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = if (state.demoMode) state.demoModeUrl else state.serverUrl,
            onValueChange = { processIntent(ServerSetupIntent.UpdateServerUrl(it)) },
            label = strings.serverUrl,
            placeholder = "https://your-server.example",
            keyboardType = KeyboardType.Uri,
            enabled = !state.demoMode,
            shouldRequestFocus = state.serverUrl.isBlank(),
            error = state.serverUrlValidationError?.message(),
        )
        AuthFields(
            state = state,
            strings = strings,
            processIntent = processIntent,
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.AutoMirrored.Filled.Help,
            text = strings.instructions.asUiText(),
            helpMessage = Localization.string("help_setup_instructions"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.A1111Instructions)) },
        )
        SwitchRow(
            icon = Icons.Default.Api,
            text = strings.demoMode,
            helpMessage = Localization.string("help_setup_demo"),
            checked = state.demoMode,
            onCheckedChange = { processIntent(ServerSetupIntent.UpdateDemoMode(it)) },
        )
        HintText(text = if (state.demoMode) strings.demoHint else strings.automaticHint)
    }
}

@Composable
internal fun SwarmUiForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.swarmFormTitle,
        subtitle = strings.swarmSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.swarmUiUrl,
            onValueChange = { processIntent(ServerSetupIntent.UpdateSwarmUiUrl(it)) },
            label = strings.serverUrl,
            placeholder = "https://your-server.example",
            keyboardType = KeyboardType.Uri,
            error = state.swarmUiUrlValidationError?.message(),
        )
        AuthFields(
            state = state,
            strings = strings,
            processIntent = processIntent,
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.AutoMirrored.Filled.Help,
            text = strings.instructions.asUiText(),
            helpMessage = Localization.string("help_setup_instructions"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.SwarmUiInstructions)) },
        )
        HintText(text = strings.swarmHint)
    }
}

@Composable
internal fun HordeForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.hordeTitle,
        subtitle = strings.hordeSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.hordeApiKey,
            onValueChange = { processIntent(ServerSetupIntent.UpdateHordeApiKey(it)) },
            label = strings.apiKey,
            placeholder = Localization.string("placeholder_api_key"),
            enabled = !state.hordeDefaultApiKey,
            keyboardType = KeyboardType.Password,
            error = state.hordeApiKeyValidationError?.message(),
        )
        SwitchRow(
            icon = Icons.Default.Api,
            text = strings.useDefaultHordeKey,
            helpMessage = Localization.string("help_setup_default_key"),
            checked = state.hordeDefaultApiKey,
            onCheckedChange = { processIntent(ServerSetupIntent.UpdateHordeDefaultApiKey(it)) },
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Cloud,
            text = strings.hordeAbout.asUiText(),
            helpMessage = Localization.string("help_setup_about"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.HordeInfo)) },
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Api,
            text = strings.hordeGetKey.asUiText(),
            helpMessage = Localization.string("help_setup_get_key"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.HordeSignUp)) },
        )
        HintText(text = strings.hordeUsage)
    }
}

@Composable
internal fun HuggingFaceForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.huggingFaceTitle,
        subtitle = strings.huggingFaceSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.huggingFaceApiKey,
            onValueChange = { processIntent(ServerSetupIntent.UpdateHuggingFaceApiKey(it)) },
            label = strings.apiKey,
            placeholder = Localization.string("placeholder_api_key"),
            keyboardType = KeyboardType.Password,
            error = state.huggingFaceApiKeyValidationError?.message(),
        )
        DropdownTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            label = strings.model.asUiText(),
            value = state.huggingFaceModel,
            items = state.huggingFaceModels,
            onItemSelected = { processIntent(ServerSetupIntent.UpdateHuggingFaceModel(it)) },
            labelContent = { SetupFieldLabel(it) },
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Cloud,
            text = strings.huggingFaceAbout.asUiText(),
            helpMessage = Localization.string("help_setup_about"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.HuggingFaceInfo)) },
        )
    }
}

@Composable
internal fun OpenAiForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.openAiTitle,
        subtitle = strings.openAiSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.openAiApiKey,
            onValueChange = { processIntent(ServerSetupIntent.UpdateOpenAiApiKey(it)) },
            label = strings.apiKey,
            placeholder = Localization.string("placeholder_api_key"),
            keyboardType = KeyboardType.Password,
            error = state.openAiApiKeyValidationError?.message(),
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Cloud,
            text = strings.openAiAbout.asUiText(),
            helpMessage = Localization.string("help_setup_about"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.OpenAiInfo)) },
        )
    }
}

@Composable
internal fun FalAiForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.falAiTitle,
        subtitle = strings.falAiSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.falAiApiKey,
            onValueChange = { processIntent(ServerSetupIntent.UpdateFalAiApiKey(it)) },
            label = strings.apiKey,
            placeholder = Localization.string("placeholder_api_key"),
            keyboardType = KeyboardType.Password,
            error = state.falAiApiKeyValidationError?.message(),
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Cloud,
            text = strings.falAiAbout.asUiText(),
            helpMessage = Localization.string("help_setup_about"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.FalAiInfo)) },
        )
    }
}

@Composable
internal fun ArliAiForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.arliAiTitle,
        subtitle = strings.arliAiSubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.arliAiApiKey,
            onValueChange = { processIntent(ServerSetupIntent.UpdateArliAiApiKey(it)) },
            label = strings.apiKey,
            placeholder = Localization.string("placeholder_api_key"),
            keyboardType = KeyboardType.Password,
            error = state.arliAiApiKeyValidationError?.message(),
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Cloud,
            text = strings.arliAiAbout.asUiText(),
            helpMessage = Localization.string("help_setup_about"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.ArliAiInfo)) },
        )
    }
}

@Composable
internal fun StabilityAiForm(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteFormScaffold(
        title = strings.stabilityTitle,
        subtitle = strings.stabilitySubtitle,
        modifier = modifier,
    ) {
        SetupTextField(
            value = state.stabilityAiApiKey,
            onValueChange = { processIntent(ServerSetupIntent.UpdateStabilityAiApiKey(it)) },
            label = strings.apiKey,
            placeholder = Localization.string("placeholder_api_key"),
            keyboardType = KeyboardType.Password,
            error = state.stabilityAiApiKeyValidationError?.message(),
        )
        SetupHelpItem(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            startIcon = Icons.Default.Cloud,
            text = strings.stabilityAbout.asUiText(),
            helpMessage = Localization.string("help_setup_about"),
            onClick = { processIntent(ServerSetupIntent.LaunchUrl(ServerSetupLink.StabilityAiInfo)) },
        )
    }
}

@Composable
private fun RemoteFormScaffold(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        FormTitle(
            title = title,
            subtitle = subtitle,
        )
        content()
    }
}
