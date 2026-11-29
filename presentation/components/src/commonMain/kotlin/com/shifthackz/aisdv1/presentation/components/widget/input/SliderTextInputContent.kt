package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.widget.action.PrimaryButton

/**
 * Renders the numeric editor draft and its applied slider value independently of draft persistence.
 *
 * @param value Applied parameter used by the slider and step buttons.
 * @param label Caption identifying the parameter for the field and slider.
 * @param text Current editor draft.
 * @param isNotApplied Whether a typed change exposes Apply.
 * @param isValid Whether the draft can be applied.
 * @param onTextChange Receives editor changes.
 * @param onFocusChanged Reports editor focus transitions.
 * @param onValueChange Requests an applied numeric change.
 * @param modifier Bounds of the editor and slider.
 * @param valueRange Inclusive slider and editor bounds.
 * @param valueDiff Step-button increment.
 * @param fractionDigits Displayed decimal precision.
 * @param steps Number of intermediate slider stops.
 * @param sliderColors Slider thumb and track palette.
 * @author Dmitriy Moroz
 */
@Composable
internal fun SliderTextInputContent(
    value: Float,
    label: String,
    text: String,
    isNotApplied: Boolean,
    isValid: Boolean,
    onTextChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    valueDiff: Float = 1f,
    fractionDigits: Int = 2,
    steps: Int = 0,
    sliderColors: SliderColors = SliderDefaults.colors(),
) {
    Column(modifier = modifier) {
        PlatformTextField(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            onFocusChange = onFocusChanged,
            value = if (fractionDigits != 0) text else text.replace(".0", ""),
            onValueChange = onTextChange,
            singleLine = true,
            keyboardType = if (fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = ImeAction.Done,
            label = label,
            placeholder = Localization.string("placeholder_number"),
            trailingContentPadding = if (isNotApplied) 0.dp else 8.dp,
            trailingIcon = {
                if (isNotApplied) {
                    PrimaryButton(
                        onClick = { text.toFloatOrNull()?.let(onValueChange) },
                        isEnabled = isValid,
                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                    ) {
                        Icon(
                            modifier = Modifier.padding(end = 4.dp),
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = LocalContentColor.current,
                        )
                        Text(
                            text = Localization.string("apply"),
                            color = LocalContentColor.current,
                        )
                    }
                } else {
                    Row {
                        val isDecrementEnabled = value > valueRange.start
                        val isIncrementEnabled = value < valueRange.endInclusive
                        IconButton(
                            enabled = isDecrementEnabled,
                            onClick = { onValueChange(value - valueDiff) },
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground.copy(
                                    alpha = if (isDecrementEnabled) 1f else 0.5f,
                                ),
                            )
                        }
                        IconButton(
                            enabled = isIncrementEnabled,
                            onClick = { onValueChange(value + valueDiff) },
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground.copy(
                                    alpha = if (isIncrementEnabled) 1f else 0.5f,
                                ),
                            )
                        }
                    }
                }
            },
        )
        PlatformSlider(
            value = value,
            contentDescription = label,
            valueRange = valueRange,
            steps = steps,
            colors = sliderColors,
            onValueChange = { onValueChange(it) },
        )
    }
}
