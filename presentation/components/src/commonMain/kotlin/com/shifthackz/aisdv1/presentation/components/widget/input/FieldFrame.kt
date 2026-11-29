package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.widget.surface.PlatformSurface

/**
 * Places a persistent caption above a rounded field surface shared by editors and dropdowns.
 * The input or menu owns its interaction.
 *
 * @param label Caption displayed above the surface when nonempty.
 * @param modifier Layout modifiers for the caption, field and supporting message.
 * @param containerColor Base color to tint the field against its surroundings.
 * @param labelColor Caption color in the resting state.
 * @param isEnabled Whether the field accepts interaction.
 * @param isActive Whether the editor has focus or its menu is open.
 * @param errorMessage Optional validation message announced with the field.
 * @param trailingContentPadding Space between a trailing action and the field edge.
 * @param labelContent Optional renderer for a nonempty caption. It inherits the surrounding
 * content color until the field supplies a focus or error color.
 * @param trailingIcon Optional trailing indicator or action.
 * @param content Input or selected value occupying the space before the trailing icon.
 * @author Dmitriy Moroz
 */
@Composable
internal fun FieldFrame(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    isEnabled: Boolean = true,
    isActive: Boolean = false,
    errorMessage: String? = null,
    trailingContentPadding: Dp = 8.dp,
    labelContent: @Composable ((String) -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val stateColor = when {
        errorMessage != null -> colors.error
        isActive && isEnabled -> colors.primary
        else -> null
    }
    val captionColor = when {
        stateColor != null -> stateColor
        isEnabled -> labelColor
        else -> labelColor.copy(alpha = 0.55f)
    }
    val fillColor = lerp(containerColor, colors.onSurface, if (isEnabled) 0.07f else 0.04f)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotEmpty()) {
            if (labelContent == null) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = captionColor,
                    style = MaterialTheme.typography.labelMedium,
                )
            } else {
                CompositionLocalProvider(
                    LocalContentColor provides (stateColor ?: LocalContentColor.current)
                ) {
                    labelContent(label)
                }
            }
        }
        val errorSemantics = if (errorMessage != null) {
            Modifier.semantics { error(errorMessage) }
        } else {
            Modifier
        }
        PlatformSurface(
            modifier = Modifier.fillMaxWidth().then(errorSemantics),
            shape = RoundedCornerShape(24.dp),
            color = fillColor,
            contentColor = if (isEnabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(
                alpha = 0.38f
            ),
            border = stateColor?.let { BorderStroke(1.dp, it) },
            shouldClipBackground = true,
            glassInset = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 50.dp)
                    .padding(
                        start = 16.dp,
                        end = if (trailingIcon == null) 16.dp else trailingContentPadding
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) { content() }
                trailingIcon?.invoke()
            }
        }
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
