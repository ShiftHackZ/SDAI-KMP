package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Shows a selectable value in the rounded platform field without opening a keyboard.
 *
 * @param value Text the user can select and copy.
 * @param label Localized caption above the value.
 * @param modifier Layout modifiers for the field and caption.
 * @author Dmitriy Moroz
 */
@Composable
fun PlatformReadOnlyTextField(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    FieldFrame(label = label, modifier = modifier) {
        SelectionContainer {
            Text(
                text = value,
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
