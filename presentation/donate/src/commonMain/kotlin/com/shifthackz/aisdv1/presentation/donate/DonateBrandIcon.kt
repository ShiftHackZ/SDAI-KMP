package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.widget.image.sdaiLogoPainter

/**
 * Displays the shared SDAI logo beside the donation introduction on both platforms.
 * The adjacent heading supplies the section's accessible label, so the illustration is decorative.
 *
 * @param modifier Size and placement of the logo within the introduction row.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonateBrandIcon(modifier: Modifier = Modifier) {
    Image(
        painter = sdaiLogoPainter(),
        contentDescription = null,
        modifier = modifier.size(36.dp),
    )
}
