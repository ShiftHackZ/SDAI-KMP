package com.shifthackz.aisdv1.presentation.configuration.setup.form.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.widget.input.PlatformTextField
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupIntent
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import com.shifthackz.aisdv1.presentation.configuration.setup.component.AuthorizationStorageRecovery
import com.shifthackz.aisdv1.presentation.configuration.setup.component.message
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings

@Composable
internal fun FormTitle(
    title: String,
    subtitle: String? = null,
) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold,
    )
    subtitle?.let {
        Text(
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            text = it,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun HintText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier.padding(top = 8.dp, bottom = 16.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
internal fun AuthFields(
    state: ServerSetupState,
    strings: ServerSetupStrings,
    processIntent: (ServerSetupIntent) -> Unit,
) {
    if (state.authorizationStorageFailure != null) {
        AuthorizationStorageRecovery(state = state, processIntent = processIntent)
        return
    }
    SetupFieldLabel(
        modifier = Modifier.padding(top = 4.dp),
        text = strings.authTitle,
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ServerSetupState.AuthType.entries.forEach { type ->
            FilterChip(
                selected = state.authType == type,
                onClick = {
                    processIntent(ServerSetupIntent.UpdateAuthType(type))
                },
                label = {
                    Text(
                        text = when (type) {
                            ServerSetupState.AuthType.ANONYMOUS -> strings.anonymous
                            ServerSetupState.AuthType.HTTP_BASIC -> strings.httpBasic
                        },
                    )
                },
            )
        }
    }
    if (state.authType == ServerSetupState.AuthType.HTTP_BASIC) {
        SetupTextField(
            value = state.login,
            onValueChange = { processIntent(ServerSetupIntent.UpdateLogin(it)) },
            label = strings.login,
            placeholder = Localization.string("placeholder_login"),
            error = state.loginValidationError?.message(),
        )
        SetupTextField(
            value = state.password,
            onValueChange = { processIntent(ServerSetupIntent.UpdatePassword(it)) },
            label = strings.password,
            placeholder = Localization.string("placeholder_password"),
            error = state.passwordValidationError?.message(),
            keyboardType = KeyboardType.Password,
            visualTransformation = if (state.passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                val image =
                    if (state.passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                val description =
                    if (state.passwordVisible) strings.hidePassword else strings.showPassword
                IconButton(
                    onClick = {
                        processIntent(
                            ServerSetupIntent.UpdatePasswordVisibility(
                                state.passwordVisible,
                            ),
                        )
                    },
                ) {
                    Icon(
                        imageVector = image,
                        contentDescription = description,
                    )
                }
            },
        )
    }
}

/**
 * Gives setup captions and the authorization heading the same left alignment and typography.
 *
 * @param text Localized caption or heading.
 * @param modifier Spacing supplied by the surrounding form.
 * @author Dmitriy Moroz
 */
@Composable
internal fun SetupFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
    )
}

/**
 * Renders a single-line setup field with a caption, optional inline hint and validation feedback.
 *
 * @param value Current form text.
 * @param onValueChange Receives user edits for the setup reducer.
 * @param label Localized visible caption.
 * @param modifier Layout modifiers for the complete field.
 * @param enabled Whether the field accepts edits.
 * @param error Inline validation feedback.
 * @param keyboardType Keyboard layout for this sort of input.
 * @param visualTransformation Display masking for sensitive values.
 * @param placeholder Example or hint shown while the editable value is empty.
 * @param shouldRequestFocus Whether to request editing focus when enabled.
 * @param trailingIcon Optional action adjacent to the editor.
 * @author Dmitriy Moroz
 */
@Composable
internal fun SetupTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    placeholder: String? = null,
    shouldRequestFocus: Boolean = false,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    PlatformTextField(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        value = value,
        onValueChange = onValueChange,
        label = label,
        containerColor = MaterialTheme.colorScheme.background,
        textColor = MaterialTheme.colorScheme.onSurface,
        hintColor = MaterialTheme.colorScheme.onSurfaceVariant,
        enabled = enabled,
        error = error,
        placeholder = placeholder,
        shouldRequestFocus = shouldRequestFocus,
        keyboardType = keyboardType,
        visualTransformation = visualTransformation,
        labelContent = { SetupFieldLabel(it) },
        trailingIcon = trailingIcon,
        singleLine = true,
    )
}
