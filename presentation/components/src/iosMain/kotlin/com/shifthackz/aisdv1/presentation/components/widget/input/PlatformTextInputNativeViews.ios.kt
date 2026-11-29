@file:OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)

package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.ui.text.input.KeyboardType
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSAttributedString
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventEditingChanged
import platform.UIKit.UIEdgeInsetsMake
import platform.UIKit.UIKeyboardType
import platform.UIKit.UIKeyboardTypeASCIICapable
import platform.UIKit.UIKeyboardTypeDecimalPad
import platform.UIKit.UIKeyboardTypeDefault
import platform.UIKit.UIKeyboardTypeEmailAddress
import platform.UIKit.UIKeyboardTypeNumberPad
import platform.UIKit.UIKeyboardTypeURL
import platform.UIKit.UILabel
import platform.UIKit.UIReturnKeyType
import platform.UIKit.UITextAutocapitalizationType
import platform.UIKit.UITextAutocorrectionType
import platform.UIKit.UITextField
import platform.UIKit.UITextFieldDelegateProtocol
import platform.UIKit.UITextFieldViewMode
import platform.UIKit.UITextView
import platform.UIKit.UITextViewDelegateProtocol
import platform.UIKit.isAccessibilityElement

/**
 * Single-line UIKit editor forwarding native text/focus changes without replacing unchanged caller text.
 *
 * @author Dmitriy Moroz
 */
internal class PlatformUITextField : UITextField(
    frame = CGRectMake(0.0, 0.0, 0.0, 0.0),
),
    UITextFieldDelegateProtocol {

    val focusRequest = NativeEditorFocusRequest()
    var onEdit: (String) -> String = { it }
    var onFocusChanged: (Boolean) -> Unit = {}

    init {
        delegate = this
        clearButtonMode = UITextFieldViewMode.UITextFieldViewModeWhileEditing
        autocapitalizationType = UITextAutocapitalizationType.UITextAutocapitalizationTypeNone
        autocorrectionType = UITextAutocorrectionType.UITextAutocorrectionTypeNo
        clipsToBounds = true
        opaque = false
        backgroundColor = UIColor.clearColor
        addTarget(
            target = this,
            action = NSSelectorFromString("editingChanged:"),
            forControlEvents = UIControlEventEditingChanged,
        )
    }

    override fun didMoveToWindow() {
        super.didMoveToWindow()
        focusRequest.onWindowChanged(this)
    }

    /**
     * Synchronizes external edits while keeping the current selection for echoed UIKit changes.
     *
     * @param value Caller-owned text to display.
     * @author Dmitriy Moroz
     */
    fun setFieldValue(value: String) {
        if (text != value) {
            text = value
        }
    }

    /**
     * Applies editing and appearance settings without reassigning secure entry on echoed edits.
     *
     * @param isEnabled Whether UIKit accepts editing gestures.
     * @param isSecure Whether UIKit masks the displayed value.
     * @param keyboardType UIKit keyboard layout requested for editing.
     * @param textColor Color of entered text.
     * @param tintColor Color of the caret and selection controls.
     * @author Dmitriy Moroz
     */
    fun configure(
        isEnabled: Boolean,
        isSecure: Boolean,
        keyboardType: UIKeyboardType,
        textColor: UIColor,
        tintColor: UIColor,
    ) {
        enabled = isEnabled
        userInteractionEnabled = isEnabled
        if (secureTextEntry != isSecure) secureTextEntry = isSecure
        this.keyboardType = keyboardType
        this.textColor = textColor
        this.tintColor = tintColor
    }

    @ObjCAction
    fun editingChanged(sender: UITextField) {
        setFieldValue(onEdit(sender.text.orEmpty()))
    }

    override fun textFieldDidBeginEditing(textField: UITextField) {
        onFocusChanged(true)
    }

    override fun textFieldDidEndEditing(textField: UITextField) {
        onFocusChanged(false)
    }

    override fun textFieldShouldReturn(textField: UITextField): Boolean {
        textField.resignFirstResponder()
        return true
    }
}

/**
 * Multiline UIKit editor retaining native selection while forwarding caller-owned text and focus changes.
 *
 * @author Dmitriy Moroz
 */
internal class PlatformUITextView : UITextView(
    frame = CGRectMake(0.0, 0.0, 0.0, 0.0),
    textContainer = null,
),
    UITextViewDelegateProtocol {

    val focusRequest = NativeEditorFocusRequest()
    var onEdit: (String) -> String = { it }
    var onFocusChanged: (Boolean) -> Unit = {}

    private val placeholderLabel = UILabel().apply {
        userInteractionEnabled = false
        isAccessibilityElement = false
        hidden = true
    }

    override fun debugDescription(): String? = "PlatformUITextView"

    init {
        delegate = this
        returnKeyType = UIReturnKeyType.UIReturnKeyDefault
        autocapitalizationType = UITextAutocapitalizationType.UITextAutocapitalizationTypeNone
        autocorrectionType = UITextAutocorrectionType.UITextAutocorrectionTypeNo
        opaque = false
        backgroundColor = UIColor.clearColor
        textContainer.setLineFragmentPadding(0.0)
        addSubview(placeholderLabel)
    }

    override fun didMoveToWindow() {
        super.didMoveToWindow()
        focusRequest.onWindowChanged(this)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        if (!placeholderLabel.hidden) {
            val placeholderHeight = placeholderLabel.intrinsicContentSize.useContents { height }
            val labelFrame = bounds.useContents {
                CGRectMake(
                    origin.x,
                    origin.y + (size.height - placeholderHeight) / 2,
                    size.width,
                    placeholderHeight,
                )
            }
            placeholderLabel.setFrame(labelFrame)
        }
    }

    /**
     * Updates the decorative hint without involving it in text selection or VoiceOver navigation.
     *
     * @param placeholder Styled text shown while the multiline editor is empty.
     * @author Dmitriy Moroz
     */
    fun setFieldPlaceholder(placeholder: NSAttributedString?) {
        if (placeholderLabel.attributedText == placeholder) return
        placeholderLabel.attributedText = placeholder
        updatePlaceholderVisibility()
        setNeedsLayout()
    }

    private fun updatePlaceholderVisibility() {
        val shouldHidePlaceholder = !text.isNullOrEmpty() || placeholderLabel.attributedText == null
        if (placeholderLabel.hidden != shouldHidePlaceholder) {
            placeholderLabel.hidden = shouldHidePlaceholder
            setNeedsLayout()
        }
    }

    /**
     * Synchronizes external edits while keeping the current selection for echoed UIKit changes.
     *
     * @param value Caller-owned text to display.
     * @author Dmitriy Moroz
     */
    fun setFieldValue(value: String) {
        if (text != value) {
            text = value
        }
        updatePlaceholderVisibility()
    }

    /**
     * Applies multiline editing permissions and appearance to the native editor.
     *
     * @param isEnabled Whether UIKit accepts text editing and selection.
     * @param keyboardType UIKit keyboard layout requested for editing.
     * @param textColor Color of entered text.
     * @param tintColor Color of the caret and selection controls.
     * @param verticalTextInset Space above and below text that centers the first line in a compact field.
     * @author Dmitriy Moroz
     */
    fun configure(
        isEnabled: Boolean,
        keyboardType: UIKeyboardType,
        textColor: UIColor,
        tintColor: UIColor,
        verticalTextInset: Double,
    ) {
        setEditable(isEnabled)
        setSelectable(isEnabled)
        userInteractionEnabled = isEnabled
        this.keyboardType = keyboardType
        this.textColor = textColor
        this.tintColor = tintColor
        if (textContainerInset.useContents { top } != verticalTextInset) {
            setTextContainerInset(UIEdgeInsetsMake(verticalTextInset, 0.0, verticalTextInset, 0.0))
        }
    }

    override fun textViewDidBeginEditing(textView: UITextView) {
        onFocusChanged(true)
    }

    override fun textViewDidEndEditing(textView: UITextView) {
        onFocusChanged(false)
    }

    override fun textViewDidChange(textView: UITextView) {
        setFieldValue(onEdit(textView.text.orEmpty()))
    }
}

/**
 * Maps shared keyboard categories to UIKit input layouts, using the system default for other types.
 *
 * @author Dmitriy Moroz
 */
internal fun KeyboardType.toUiKeyboardType(): UIKeyboardType = when (this) {
    KeyboardType.Ascii -> UIKeyboardTypeASCIICapable
    KeyboardType.Decimal -> UIKeyboardTypeDecimalPad
    KeyboardType.Email -> UIKeyboardTypeEmailAddress
    KeyboardType.Number -> UIKeyboardTypeNumberPad
    KeyboardType.Uri -> UIKeyboardTypeURL
    else -> UIKeyboardTypeDefault
}
