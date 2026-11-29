@file:OptIn(ExperimentalForeignApi::class)

package com.shifthackz.aisdv1.presentation.components.widget.input

import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIView

/**
 * Requests first responder once per enabled focus request, after UIKit attaches the editor to a window.
 * A user dismissal does not cause the editor to request focus again.
 *
 * @author Dmitriy Moroz
 */
internal class NativeEditorFocusRequest {
    private var shouldRequestFocus = false
    private var hasRequestedFocus = false

    /**
     * Records the current request and attempts focus if the editor is already attached.
     *
     * @param editor UIKit text editor that should become first responder.
     * @param shouldRequestFocus Whether the enabled editor should request focus.
     * @author Dmitriy Moroz
     */
    fun update(editor: UIView, shouldRequestFocus: Boolean) {
        if (!shouldRequestFocus) hasRequestedFocus = false
        this.shouldRequestFocus = shouldRequestFocus
        onWindowChanged(editor)
    }

    /**
     * Completes a pending request when the editor enters a window.
     *
     * @param editor UIKit text editor whose window may have changed.
     * @author Dmitriy Moroz
     */
    fun onWindowChanged(editor: UIView) {
        if (shouldRequestFocus && !hasRequestedFocus && editor.window != null) {
            hasRequestedFocus = editor.becomeFirstResponder()
        }
    }
}
