@file:OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)

package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.shifthackz.aisdv1.presentation.components.platform.LocalPlatformControlBackgroundColor
import com.shifthackz.aisdv1.presentation.components.platform.toUIColor
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSAttributedString
import platform.Foundation.create
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIFont
import platform.UIKit.UIReturnKeyType
import platform.UIKit.setAccessibilityLabel

/**
 * Hosts a native UIKit text editor inside the shared frame. Cooperative touch handling lets the
 * surrounding Compose list consume drags before UIKit takes over taps, selection and the edit menu.
 *
 * @param value Current untransformed text.
 * @param onEdit Receives a native edit and returns the accepted text.
 * @param onFocusChange Reports changes to the native first responder.
 * @param label Accessible name for the native editor.
 * @param placeholder Hint shown only for an empty value.
 * @param placeholderColor Foreground color of the empty hint.
 * @param style Font and foreground color of editable text.
 * @param modifier Bounds of the editor inside the field surface.
 * @param isEnabled Whether the editor accepts focus and input.
 * @param shouldRequestFocus Whether to focus the enabled editor after it attaches to a window.
 * @param isSingleLine Selects a UITextField or a growing UITextView.
 * @param keyboardOptions Requested UIKit keyboard layout and return action.
 * @param visualTransformation Requests secure entry for a masked single-line value.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalComposeUiApi::class)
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
    var isFocused by remember { mutableStateOf(false) }
    NativeEditorFocusRetention(isFocused = isFocused)
    val reportFocus: (Boolean) -> Unit = { hasFocus ->
        isFocused = hasFocus
        onFocusChange(hasFocus)
    }
    val textColor = style.color.toUIColor()
    val tintColor = MaterialTheme.colorScheme.primary.toUIColor()
    val backingColor = (LocalPlatformControlBackgroundColor.current
        ?: MaterialTheme.colorScheme.surface).toUIColor()
    val density = LocalDensity.current
    val fontSize = with(density) { style.fontSize.toDp().value.toDouble() }
    val font = remember(fontSize) { UIFont.systemFontOfSize(fontSize) }
    val nativePlaceholder = remember(placeholder, placeholderColor, font) {
        placeholder?.takeIf { it.isNotEmpty() }?.let {
            NSAttributedString.create(
                string = it,
                attributes = mapOf(
                    NSFontAttributeName to font,
                    NSForegroundColorAttributeName to placeholderColor.toUIColor(),
                ),
            )
        }
    }
    val lineHeight = with(density) { style.lineHeight.toDp() }
    val singleLineHeight = maxOf(50.dp, lineHeight + 24.dp)
    val nativeKeyboard = keyboardOptions.keyboardType.toUiKeyboardType()
    val returnKey = when (keyboardOptions.imeAction) {
        ImeAction.Next -> UIReturnKeyType.UIReturnKeyNext
        ImeAction.Go -> UIReturnKeyType.UIReturnKeyGo
        ImeAction.Search -> UIReturnKeyType.UIReturnKeySearch
        ImeAction.Send -> UIReturnKeyType.UIReturnKeySend
        else -> UIReturnKeyType.UIReturnKeyDone
    }
    val properties = UIKitInteropProperties(
        interactionMode = if (isEnabled) UIKitInteropInteractionMode.Cooperative(500) else null,
        isNativeAccessibilityEnabled = true,
        placedAsOverlay = false,
    )

    if (isSingleLine) {
        UIKitView(
            modifier = modifier.height(singleLineHeight),
            factory = { PlatformUITextField() },
            update = { editor ->
                editor.onEdit = onEdit
                editor.onFocusChanged = reportFocus
                editor.configure(
                    isEnabled = isEnabled,
                    isSecure = visualTransformation != VisualTransformation.None,
                    keyboardType = nativeKeyboard,
                    textColor = textColor,
                    tintColor = tintColor,
                )
                editor.returnKeyType = returnKey
                editor.font = font
                editor.backgroundColor = backingColor
                editor.setAccessibilityLabel(label)
                editor.attributedPlaceholder = nativePlaceholder
                editor.setFieldValue(value)
                editor.focusRequest.update(editor, isEnabled && shouldRequestFocus)
            },
            properties = properties,
        )
    } else {
        val textMeasurer = rememberTextMeasurer()
        val verticalTextInset = ((singleLineHeight.value - font.lineHeight) / 2).coerceAtLeast(0.0)
        BoxWithConstraints(modifier = modifier) {
            val lines = textMeasurer.measure(
                text = value,
                style = style,
                maxLines = FIELD_MAX_LINES,
                constraints = Constraints(maxWidth = constraints.maxWidth),
            ).lineCount.coerceAtLeast(1)
            UIKitView(
                modifier = Modifier.fillMaxWidth()
                    .height(maxOf(singleLineHeight, lineHeight * lines + 24.dp)),
                factory = { PlatformUITextView() },
                update = { editor ->
                    editor.onEdit = onEdit
                    editor.onFocusChanged = reportFocus
                    editor.configure(
                        isEnabled = isEnabled,
                        keyboardType = nativeKeyboard,
                        textColor = textColor,
                        tintColor = tintColor,
                        verticalTextInset = verticalTextInset,
                    )
                    editor.font = font
                    editor.backgroundColor = backingColor
                    editor.setAccessibilityLabel(label)
                    editor.setScrollEnabled(lines == FIELD_MAX_LINES)
                    editor.setFieldPlaceholder(nativePlaceholder)
                    editor.setFieldValue(value)
                    editor.focusRequest.update(editor, isEnabled && shouldRequestFocus)
                },
                properties = properties,
            )
        }
    }
}
