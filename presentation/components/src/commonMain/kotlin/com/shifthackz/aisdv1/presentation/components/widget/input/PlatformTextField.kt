package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Edits caller-owned text in a rounded field with a persistent caption.
 * The platform editor handles the keyboard, text selection and clipboard interactions.
 *
 * @param value Current untransformed text.
 * @param onValueChange Receives user edits for publication by the caller.
 * @param label Localized caption and accessible editor name.
 * @param modifier Layout modifiers for the complete field.
 * @param containerColor Base tint of the input surface.
 * @param textColor Foreground color of entered text.
 * @param hintColor Caption color when the field is idle.
 * @param enabled Whether text input is interactive.
 * @param error Optional validation message displayed underneath the field.
 * @param keyboardType Requested keyboard category.
 * @param visualTransformation Presentation of the value, such as password masking.
 * @param singleLine Whether the editor accepts a single line of text.
 * @param imeAction Requested keyboard action for finishing or advancing editing.
 * @param onFocusChange Reports whether the editor has focus.
 * @param placeholder Muted hint shown inside the editor while its value is empty.
 * @param shouldRequestFocus Whether to request editing focus when the field first becomes enabled.
 * @param filterInput Normalizes or rejects proposed edits before they reach the caller.
 * @param trailingContentPadding Space between a trailing action and the field edge.
 * @param labelContent Optional renderer for the visible caption, with the field's focus or error color when active.
 * @param trailingIcon Optional visual indicator or action beside the editor.
 * @author Dmitriy Moroz
 */
@Composable
fun PlatformTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    hintColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = false,
    imeAction: ImeAction = ImeAction.Default,
    onFocusChange: ((Boolean) -> Unit)? = null,
    placeholder: String? = null,
    shouldRequestFocus: Boolean = false,
    filterInput: ((String) -> String)? = null,
    trailingContentPadding: Dp = 8.dp,
    labelContent: @Composable ((String) -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = if (enabled) textColor else textColor.copy(alpha = 0.38f),
    )
    FieldFrame(
        label = label,
        modifier = modifier,
        containerColor = containerColor,
        labelColor = hintColor,
        isEnabled = enabled,
        isActive = isFocused,
        errorMessage = error,
        trailingContentPadding = trailingContentPadding,
        labelContent = labelContent,
        trailingIcon = trailingIcon,
    ) {
        PlatformFieldEditor(
            value = value,
            onEdit = { proposedText ->
                val acceptedText = filterInput?.invoke(proposedText) ?: proposedText
                if (filterInput == null || acceptedText != value) onValueChange(acceptedText)
                acceptedText
            },
            onFocusChange = {
                isFocused = it
                onFocusChange?.invoke(it)
            },
            label = label,
            placeholder = placeholder,
            placeholderColor = hintColor.copy(alpha = hintColor.alpha * if (enabled) 0.72f else 0.52f),
            style = style,
            modifier = Modifier.fillMaxWidth(),
            isEnabled = enabled,
            shouldRequestFocus = shouldRequestFocus,
            isSingleLine = singleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            visualTransformation = visualTransformation,
        )
    }
}

/**
 * Supplies only the editable region so the same field frame can host native or Compose text input.
 *
 * @param value Current untransformed text.
 * @param onEdit Receives a proposed edit and returns the text the editor should display.
 * @param onFocusChange Reports whether the editor owns input focus.
 * @param label Accessible name for the editing region.
 * @param placeholder Hint shown only for an empty value.
 * @param placeholderColor Foreground color of the empty hint.
 * @param style Font and foreground color of editable text.
 * @param modifier Bounds of the editor inside the field surface.
 * @param isEnabled Whether the editor can receive input.
 * @param shouldRequestFocus Whether this enabled editor should request focus when it appears.
 * @param isSingleLine Whether to restrict the editor to one line.
 * @param keyboardOptions Requested system keyboard layout and IME action.
 * @param visualTransformation Display transformation, with the original text retained for editing.
 * @author Dmitriy Moroz
 */
@Composable
internal expect fun PlatformFieldEditor(
    value: String,
    onEdit: (String) -> String,
    onFocusChange: (Boolean) -> Unit,
    label: String,
    placeholder: String?,
    placeholderColor: Color,
    style: TextStyle,
    modifier: Modifier,
    isEnabled: Boolean,
    shouldRequestFocus: Boolean,
    isSingleLine: Boolean,
    keyboardOptions: KeyboardOptions,
    visualTransformation: VisualTransformation,
)

internal const val FIELD_MAX_LINES = 4
