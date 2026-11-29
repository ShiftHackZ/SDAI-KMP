package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Hosts Compose editing, selection and Android IME actions inside the shared field frame.
 *
 * @param value Current untransformed text.
 * @param onEdit Receives proposed edits before they reach the caller.
 * @param onFocusChange Reports changes to editing focus.
 * @param label Accessible name for the editor.
 * @param placeholder Hint shown only for an empty value.
 * @param placeholderColor Foreground color of the empty hint.
 * @param style Font and foreground color of editable text.
 * @param modifier Bounds of the editor inside the field surface.
 * @param isEnabled Whether the editor accepts focus and input.
 * @param shouldRequestFocus Whether to focus the editor when it appears enabled.
 * @param isSingleLine Whether to restrict the editor to one line.
 * @param keyboardOptions Requested Android IME layout and action.
 * @param visualTransformation Presentation of the value while editing.
 * @author Dmitriy Moroz
 */
@Composable
internal actual fun PlatformFieldEditor(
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
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isEnabled, shouldRequestFocus) {
        if (isEnabled && shouldRequestFocus) focusRequester.requestFocus()
    }
    BasicTextField(
        value = value,
        onValueChange = { onEdit(it) },
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .semantics(mergeDescendants = true) { contentDescription = label },
        enabled = isEnabled,
        textStyle = style,
        keyboardOptions = keyboardOptions,
        singleLine = isSingleLine,
        maxLines = if (isSingleLine) 1 else FIELD_MAX_LINES,
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.defaultMinSize(minHeight = 50.dp).padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
                    Text(
                        text = placeholder,
                        color = placeholderColor,
                        style = style,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                innerTextField()
            }
        },
    )
}
