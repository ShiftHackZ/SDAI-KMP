package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.extensions.shimmer

/**
 * Presents the selected value or a loading indicator in the same rounded frame as a text editor.
 * The owning menu supplies the anchor modifier, which handles expansion and accessibility actions.
 *
 * @param label Localized caption shown above the anchor.
 * @param value Display text for the current selection.
 * @param modifier Menu anchor modifiers applied to the caption and field.
 * @param isExpanded Whether the associated menu is visible.
 * @param isEnabled Whether the menu can be opened.
 * @param isLoading Whether choices are loading and the anchor displays a shimmer.
 * @param labelContent Optional renderer for the visible caption, with the field's active color when expanded.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DropdownFieldAnchor(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = false,
    isEnabled: Boolean = true,
    isLoading: Boolean = false,
    labelContent: @Composable ((String) -> Unit)? = null,
) {
    FieldFrame(
        label = label,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = label
            if (!isEnabled) disabled()
        },
        isEnabled = isEnabled,
        isActive = isExpanded,
        labelContent = labelContent,
        trailingIcon = if (isLoading) null else {
            { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) }
        },
    ) {
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .shimmer(),
            )
        } else {
            Text(
                text = value,
                modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
