package com.shifthackz.aisdv1.presentation.donate.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState

/**
 * Supplies independent content snapshots for external-support and store-support tab configurations.
 *
 * @author Dmitriy Moroz
 */
internal class DonatePreviewParameterProvider : PreviewParameterProvider<DonatePreviewCase> {
    private val supporter = DonatePreviewFixtures.supporter
    private val populated = DonationOptionsState(
        isLoadingOptions = false,
        donationGroups = DonatePreviewFixtures.paymentGroups
    )
    private val group = populated.donationGroups.first()
    private val option = group.options.first()
    private val longGroups = List(20) { group.copy(id = "network-$it", title = "Network $it") }
    private val storeTabs = setOf(DonateScreenTab.TIP_JAR, DonateScreenTab.SUPPORTERS)
    private val cases = listOf(
        DonatePreviewCase(
            "Store container loading",
            tab = DonateScreenTab.TIP_JAR,
            tabs = storeTabs
        ),
        DonatePreviewCase(
            "Store container choices", tab = DonateScreenTab.TIP_JAR, tabs = storeTabs,
            tips = TipJarState(isLoading = false, products = DonatePreviewFixtures.tipProducts)
        ),
        DonatePreviewCase(
            "Store container error", tab = DonateScreenTab.TIP_JAR, tabs = storeTabs,
            tips = TipJarState(isLoading = false, hasError = true)
        ),
        DonatePreviewCase(
            "Store container supporters", tab = DonateScreenTab.SUPPORTERS, tabs = storeTabs,
            supporters = SupportersState(false, DonatePreviewFixtures.mixed)
        ),
        DonatePreviewCase("Payment loading", options = DonationOptionsState()),
        DonatePreviewCase("Payment empty"),
        DonatePreviewCase("Payment choices", options = populated),
        DonatePreviewCase(
            "Saved payment choices",
            options = populated.copy(isUsingCachedOptions = true)
        ),
        DonatePreviewCase(
            "Saved choices retrying",
            options = populated.copy(isUsingCachedOptions = true, isLoadingOptions = true)
        ),
        DonatePreviewCase(
            "Payment error",
            options = DonationOptionsState(isLoadingOptions = false, hasOptionsError = true)
        ),
        DonatePreviewCase(
            "Uncached retrying",
            options = DonationOptionsState(hasOptionsError = true)
        ),
        DonatePreviewCase(
            "All currency icons",
            options = populated.copy(
                donationGroups = listOf(
                    group.copy(
                        options = listOf(
                            option.copy(
                                assets = listOf(
                                    DonationAsset("BTC", "btc"),
                                    DonationAsset("ETH", "eth"),
                                    DonationAsset("USDT", "usdt"),
                                    DonationAsset("USDC", "usdc"),
                                    DonationAsset("BNB", "bnb")
                                )
                            )
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Future currency icon",
            options = populated.copy(
                donationGroups = listOf(
                    group.copy(
                        options = listOf(
                            option.copy(assets = listOf(DonationAsset("NEW", "unknown")))
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Payment provider link",
            options = populated.copy(
                donationGroups = listOf(
                    DonationGroup(
                        "provider",
                        "Support the project",
                        "",
                        true,
                        listOf(
                            DonationOption(
                                "provider-link",
                                DonationOptionKind.LINK,
                                "Open provider",
                                url = "https://example.com/support"
                            )
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Long network and address",
            options = populated.copy(
                donationGroups = listOf(
                    group.copy(
                        title = "A network with a long published display name",
                        network = "A detailed network name that wraps on compact displays",
                        options = listOf(option.copy(address = "bc1q" + "0123456789".repeat(8)))
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Multiple choices per network",
            options = populated.copy(
                donationGroups = listOf(
                    group.copy(
                        options = listOf(
                            option,
                            option.copy(id = "another", address = "A second destination")
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Long payment list",
            options = populated.copy(donationGroups = longGroups)
        ),
        DonatePreviewCase(
            "Long payment list scrolled",
            options = populated.copy(donationGroups = longGroups),
            firstVisibleItem = 12
        ),
        DonatePreviewCase(
            "Supporters loading",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState()
        ),
        DonatePreviewCase("Supporters empty", tab = DonateScreenTab.SUPPORTERS),
        DonatePreviewCase(
            "Single supporter",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, listOf(supporter))
        ),
        DonatePreviewCase(
            "Without message",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, listOf(supporter.copy(message = "")))
        ),
        DonatePreviewCase(
            "Blank message",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, listOf(supporter.copy(message = "   ")))
        ),
        DonatePreviewCase(
            "Multiline message",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(
                false,
                listOf(supporter.copy(message = "Thank you.\nKeep creating!"))
            )
        ),
        DonatePreviewCase(
            "Long message",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(
                false,
                listOf(
                    supporter.copy(
                        message = "Thank you for making creative tools available. ".repeat(
                            10
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Long name",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(
                false,
                listOf(supporter.copy(name = "A supporter with a long display name"))
            )
        ),
        DonatePreviewCase(
            "Unicode name and message",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(
                false,
                listOf(supporter.copy(name = "Олексій", message = "Дякую! 🎨 ありがとうございます！"))
            )
        ),
        DonatePreviewCase(
            "Blank name",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, listOf(supporter.copy(name = "")))
        ),
        DonatePreviewCase(
            "Unformatted date",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, listOf(supporter.copy(date = "Nov 2026")))
        ),
        DonatePreviewCase(
            "Mixed supporters",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, DonatePreviewFixtures.mixed)
        ),
        DonatePreviewCase(
            "Long list top",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, DonatePreviewFixtures.many)
        ),
        DonatePreviewCase(
            "Long list lower rows",
            tab = DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, DonatePreviewFixtures.many),
            firstVisibleItem = 12
        ),
        DonatePreviewCase(
            "Payments ready while supporters load",
            options = populated,
            supporters = SupportersState()
        ),
        DonatePreviewCase(
            "Supporters ready while payments load",
            tab = DonateScreenTab.SUPPORTERS,
            options = DonationOptionsState(),
            supporters = SupportersState(false, listOf(supporter))
        ),
    )
    override val values: Sequence<DonatePreviewCase> = cases.asSequence()

    /**
     * Names the tab/content scenario shown in the preview picker.
     *
     * @param index Ordered snapshot position.
     * @author Dmitriy Moroz
     */
    override fun getDisplayName(index: Int): String = cases[index].name
}
