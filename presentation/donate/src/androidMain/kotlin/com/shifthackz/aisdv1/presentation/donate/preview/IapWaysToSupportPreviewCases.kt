package com.shifthackz.aisdv1.presentation.donate.preview

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection

/**
 * Supplies full-page previews for StoreKit and the Play Store, including both Play catalog load orders.
 *
 * @param backendReady Sample populated backend catalog shared with backend-only previews.
 * @author Dmitriy Moroz
 */
internal fun iapWaysToSupportPreviewCases(backendReady: DonationOptionsState): List<DonatePreviewCase> {
    val tipsLoading = TipJarState()
    val tipsEmpty = TipJarState(isLoading = false)
    val tipsReady = tipsEmpty.copy(products = DonatePreviewFixtures.tipProducts)
    val tipsFailed = tipsEmpty.copy(hasError = true)
    val backendLoading = DonationOptionsState()
    val backendEmpty = DonationOptionsState(isLoadingOptions = false)
    val backendFailed = backendEmpty.copy(hasOptionsError = true)
    val backendCached = backendReady.copy(isUsingCachedOptions = true)
    val storeOnly = setOf(WaysToSupportSection.TIP_JAR)
    val playSections = WaysToSupportSection.entries.toSet()
    val payments = listOf(
        "Purchase in progress" to tipsReady.copy(isPurchasing = true),
        "Purchase error with prices" to tipsReady.copy(hasError = true),
        "Pending payment" to tipsReady.copy(hasPendingNotice = true),
        "Thank you" to tipsReady.copy(hasCompletedTip = true),
        "Thank you and pending notice" to tipsReady.copy(
            hasCompletedTip = true,
            hasPendingNotice = true
        ),
    )
    val ios = (
            listOf(
                "Loading" to tipsLoading,
                "Tips available" to tipsReady,
                "Empty store catalog" to tipsEmpty,
                "Store error" to tipsFailed,
                "Retrying store error" to tipsFailed.copy(isLoading = true),
            ) + payments + tipsReady.products.map { product ->
                "${product.title} only" to tipsReady.copy(products = listOf(product))
            } + (
                    "Long store metadata" to tipsReady.copy(
                        products = listOf(
                            tipsReady.products.first().copy(
                                title = "A longer localized product title for supporting continued development",
                                description = "Optional support for the app and its continued development. ".repeat(
                                    3
                                ),
                                formattedPrice = "1.234,99 €",
                            )
                        )
                    )
                    )
            ).map { (name, tips) ->
            DonatePreviewCase(
                "iOS · $name",
                sections = storeOnly,
                tips = tips
            )
        }
    val playResults = listOf(
        "Tips available" to tipsReady,
        "Tips empty" to tipsEmpty,
        "Store error" to tipsFailed
    )
        .flatMap { (tipName, tips) ->
            listOf(
                "backend ready" to backendReady,
                "backend empty" to backendEmpty,
                "backend error" to backendFailed,
                "backend cached" to backendCached,
            ).map { (backendName, options) ->
                DonatePreviewCase(
                    "Play Store · $tipName, $backendName",
                    sections = playSections,
                    tips = tips,
                    options = options
                )
            }
        }
    val playTransitions = listOf(
        Triple("Both catalogs loading", tipsLoading, backendLoading),
        Triple("Waiting for backend", tipsReady, backendLoading),
        Triple("Waiting for store", tipsLoading, backendReady),
        Triple("Waiting for backend after store error", tipsFailed, backendLoading),
        Triple("Waiting for store after backend error", tipsLoading, backendFailed),
        Triple(
            "Retrying both errors",
            tipsFailed.copy(isLoading = true),
            backendFailed.copy(isLoadingOptions = true)
        ),
        Triple(
            "Retrying store with backend choices",
            tipsFailed.copy(isLoading = true),
            backendReady
        ),
        Triple(
            "Retrying backend with tips",
            tipsReady,
            backendFailed.copy(isLoadingOptions = true)
        ),
        Triple("Refreshing saved choices", tipsReady, backendCached.copy(isLoadingOptions = true)),
        Triple(
            "Thank you with backend error",
            tipsReady.copy(hasCompletedTip = true),
            backendFailed
        ),
    ).map { (name, tips, options) ->
        DonatePreviewCase(
            "Play Store · $name",
            sections = playSections,
            tips = tips,
            options = options
        )
    }
    val playPayments = payments.map { (name, tips) ->
        DonatePreviewCase(
            "Play Store · $name",
            sections = playSections,
            tips = tips,
            options = backendReady
        )
    }
    return ios + playResults + playTransitions + playPayments + listOf(
        DonatePreviewCase(
            "iOS · Supporters",
            tab = DonateScreenTab.SUPPORTERS,
            sections = storeOnly,
            supporters = SupportersState(false, DonatePreviewFixtures.mixed),
        ),
        DonatePreviewCase(
            "Play Store · Scrolled to tips and backend choices",
            sections = playSections,
            tips = tipsReady,
            options = backendReady,
            firstVisibleItem = tipsReady.products.size,
        ),
    )
}
