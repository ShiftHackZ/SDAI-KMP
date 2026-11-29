@file:OptIn(ExperimentalMaterial3Api::class)

package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.core.model.UiText
import com.shifthackz.aisdv1.core.model.asString
import com.shifthackz.aisdv1.core.model.asUiText

/**
 * Displays a read-only single-choice field and menu, with a loading placeholder inside the field.
 * Selecting the current value closes the menu without emitting another selection.
 *
 * @param modifier Layout modifiers for the menu anchor and field.
 * @param loading Suppresses selection and shows a shimmer while choices load.
 * @param label Localized field caption.
 * @param value Current selection, or null for an empty field.
 * @param items Available choices in display order.
 * @param onItemSelected Receives a newly selected value different from the current selection.
 * @param displayDelegate Converts each choice to its localized display label.
 * @param isInitiallyExpanded Initial menu visibility; later changes are owned by user interaction.
 * @param isEnabled Whether the field and menu accept input.
 * @param labelContent Optional renderer for the visible caption, with the field's active color when expanded.
 * @author Dmitriy Moroz
 */
@Composable
fun <T : Any> DropdownTextField(
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    label: UiText = UiText.empty,
    value: T?,
    items: List<T> = emptyList(),
    onItemSelected: (T) -> Unit = {},
    displayDelegate: (T) -> UiText = { t -> t.toString().asUiText() },
    isInitiallyExpanded: Boolean = false,
    isEnabled: Boolean = true,
    labelContent: @Composable ((String) -> Unit)? = null,
) {
    var isExpanded by remember { mutableStateOf(isInitiallyExpanded) }
    val canExpand = isEnabled && !loading
    val isMenuVisible = isExpanded && canExpand
    ExposedDropdownMenuBox(
        modifier = modifier,
        expanded = isMenuVisible,
        onExpandedChange = { if (canExpand) isExpanded = it },
    ) {
        DropdownFieldAnchor(
            label = label.asString(),
            value = value?.let { displayDelegate(it).asString() }.orEmpty(),
            modifier = Modifier.menuAnchor(
                ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                enabled = canExpand
            ),
            isExpanded = isMenuVisible,
            isEnabled = canExpand,
            isLoading = loading,
            labelContent = labelContent,
        )
        ExposedDropdownMenu(
            expanded = isMenuVisible,
            onDismissRequest = { isExpanded = false },
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(displayDelegate(item).asString()) },
                    onClick = {
                        isExpanded = false
                        if (value == item) return@DropdownMenuItem
                        onItemSelected(item)
                    },
                )
            }
        }
    }
}
