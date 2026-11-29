package com.shifthackz.aisdv1.presentation.generation.upscaler

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.UpscalerImageSize
import com.shifthackz.aisdv1.presentation.components.widget.input.PlatformReadOnlyTextField

/**
 * Shows predicted output dimensions as selectable read-only fields without opening a keyboard.
 *
 * @param size Expected pixel dimensions; null displays placeholders before input/model selection.
 * @param modifier Placement of the two-field row.
 * @author Dmitriy Moroz
 */
@Composable
internal fun UpscalerOutputSizeFields(size: UpscalerImageSize?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlatformReadOnlyTextField(
            value = size?.width?.toString() ?: "—",
            label = Localization.string("width"),
            modifier = Modifier.weight(1f),
        )
        PlatformReadOnlyTextField(
            value = size?.height?.toString() ?: "—",
            label = Localization.string("height"),
            modifier = Modifier.weight(1f),
        )
    }
}
