package com.shifthackz.aisdv1.presentation.donate.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState

/**
 * Supplies store loading, recovery and payment-feedback snapshots without a graph or store connection.
 *
 * @author Dmitriy Moroz
 */
internal class TipJarPreviewParameterProvider : PreviewParameterProvider<TipJarPreviewCase> {
    private val ready = TipJarState(isLoading = false, products = DonatePreviewFixtures.tipProducts)
    private val cases = listOf(
        TipJarPreviewCase("Initial loading", TipJarState()),
        TipJarPreviewCase("Products unavailable", TipJarState(isLoading = false)),
        TipJarPreviewCase("Store error", TipJarState(isLoading = false, hasError = true)),
        TipJarPreviewCase("Store error retrying", TipJarState(hasError = true)),
        TipJarPreviewCase("Support choices", ready),
        TipJarPreviewCase("Purchasing", ready.copy(isPurchasing = true)),
        TipJarPreviewCase("Purchase error with choices", ready.copy(hasError = true)),
        TipJarPreviewCase("Request submitted", ready.copy(hasPendingNotice = true)),
        TipJarPreviewCase("Verified thanks", ready.copy(hasCompletedTip = true)),
        TipJarPreviewCase(
            "Thanks and submission notice",
            ready.copy(hasCompletedTip = true, hasPendingNotice = true)
        ),
        TipJarPreviewCase("Small tip only", ready.copy(products = listOf(ready.products[0]))),
        TipJarPreviewCase("Medium tip only", ready.copy(products = listOf(ready.products[1]))),
        TipJarPreviewCase("Large tip only", ready.copy(products = listOf(ready.products[2]))),
        TipJarPreviewCase(
            "Long store metadata",
            ready.copy(
                products = listOf(
                    ready.products.first().copy(
                        title = "A longer localized product title for supporting continued development",
                        description = "Optional support for the app and its continued development. ".repeat(
                            3
                        ),
                        formattedPrice = "1.234,99 €",
                    )
                )
            ),
        ),
    )
    override val values: Sequence<TipJarPreviewCase> = cases.asSequence()

    /**
     * Names the product or payment state in the preview picker.
     *
     * @param index Ordered snapshot position.
     * @author Dmitriy Moroz
     */
    override fun getDisplayName(index: Int): String = cases[index].name
}
