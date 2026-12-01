package com.shifthackz.aisdv1.presentation.donate.preview

import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState

/**
 * Names a fixed store snapshot for the preview picker without initiating purchases.
 *
 * @param name Descriptive picker label.
 * @param state Product availability and payment feedback to render.
 * @author Dmitriy Moroz
 */
internal data class TipJarPreviewCase(
    val name: String,
    val state: TipJarState,
)
