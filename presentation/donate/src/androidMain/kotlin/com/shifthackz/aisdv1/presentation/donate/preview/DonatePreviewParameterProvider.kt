package com.shifthackz.aisdv1.presentation.donate.preview

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.presentation.donate.DonateState

/**
 * Supplies both tabs across loading, retry, saved content, currency artwork and acknowledgements.
 *
 * @author Dmitriy Moroz
 */
internal class DonatePreviewParameterProvider : PreviewParameterProvider<DonatePreviewCase> {
    private val supporter = DonatePreviewFixtures.supporter
    private val populated = DonateState(
        isSupportersTab = true,
        isLoadingOptions = false,
        isLoadingSupporters = false,
        supporters = listOf(supporter),
        donationGroups = DonatePreviewFixtures.paymentGroups
    )
    private val group = populated.donationGroups.first()
    private val option = group.options.first()
    private val cases = listOf(
        DonatePreviewCase("Supporters loading", DonateState(isSupportersTab = true)),
        DonatePreviewCase("Supporters empty", populated.copy(supporters = emptyList())),
        DonatePreviewCase(
            "Saved payment choices",
            populated.copy(isSupportersTab = false, isUsingCachedOptions = true)
        ),
        DonatePreviewCase(
            "Saved choices retrying",
            populated.copy(
                isSupportersTab = false,
                isUsingCachedOptions = true,
                isLoadingOptions = true
            )
        ),
        DonatePreviewCase(
            "Uncached retrying",
            DonateState(hasOptionsError = true, isLoadingSupporters = false)
        ),
        DonatePreviewCase(
            "Payment empty",
            populated.copy(isSupportersTab = false, donationGroups = emptyList())
        ),
        DonatePreviewCase(
            "Supporters ready while payments load",
            populated.copy(isLoadingOptions = true)
        ),
        DonatePreviewCase(
            "Payments ready while supporters load",
            populated.copy(isSupportersTab = false, isLoadingSupporters = true)
        ),
        DonatePreviewCase(
            "All currency icons",
            populated.copy(
                isSupportersTab = false,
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
            populated.copy(
                isSupportersTab = false,
                donationGroups = listOf(
                    group.copy(
                        options = listOf(
                            option.copy(
                                assets = listOf(
                                    DonationAsset("NEW", "unknown")
                                )
                            )
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Payment provider link",
            populated.copy(
                isSupportersTab = false,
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
            populated.copy(
                isSupportersTab = false,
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
            populated.copy(
                isSupportersTab = false,
                donationGroups = listOf(
                    group.copy(
                        options = listOf(
                            option,
                            DonationOption(
                                "another",
                                DonationOptionKind.CRYPTO,
                                "Alternative address",
                                address = "A second destination"
                            )
                        )
                    )
                )
            )
        ),
        DonatePreviewCase(
            "Long payment list",
            populated.copy(
                isSupportersTab = false,
                donationGroups = List(20) { group.copy(id = "network-$it", title = "Network $it") })
        ),
        DonatePreviewCase(
            "Long payment list scrolled",
            populated.copy(
                isSupportersTab = false,
                donationGroups = List(20) {
                    group.copy(
                        id = "network-$it",
                        title = "Network $it"
                    )
                }),
            firstVisibleItem = 12
        ),
        DonatePreviewCase("Payment choices", populated.copy(isSupportersTab = false)),
        DonatePreviewCase("Loading", DonateState()),
        DonatePreviewCase(
            "Payment error",
            DonateState(
                isLoadingSupporters = false,
                isLoadingOptions = false,
                hasOptionsError = true
            )
        ),
        DonatePreviewCase(
            "No payment options or supporters",
            DonateState(isLoadingOptions = false, isLoadingSupporters = false)
        ),
        DonatePreviewCase("Single supporter", populated),
        DonatePreviewCase(
            "Without message",
            populated.copy(supporters = listOf(supporter.copy(message = "")))
        ),
        DonatePreviewCase(
            "Blank message",
            populated.copy(supporters = listOf(supporter.copy(message = "   ")))
        ),
        DonatePreviewCase(
            "Multiline message", populated.copy(
                supporters = listOf(
                    supporter.copy(message = "Thank you for the app.\nIt is great to create images on the go.\nKeep up the good work!"),
                )
            )
        ),
        DonatePreviewCase(
            "Long message", populated.copy(
                supporters = listOf(
                    supporter.copy(
                        message = "Thank you for continuing to improve this project and making creative tools available to more people. ".repeat(
                            4
                        )
                    ),
                )
            )
        ),
        DonatePreviewCase(
            "Long name", populated.copy(
                supporters = listOf(
                    supporter.copy(name = "A supporter with a long display name"),
                )
            )
        ),
        DonatePreviewCase(
            "Unicode name and message", populated.copy(
                supporters = listOf(
                    supporter.copy(name = "Олексій", message = "Дякую! 🎨 ありがとうございます！"),
                )
            )
        ),
        DonatePreviewCase(
            "Blank name",
            populated.copy(supporters = listOf(supporter.copy(name = "")))
        ),
        DonatePreviewCase(
            "Unformatted date", populated.copy(
                supporters = listOf(
                    supporter.copy(date = "Nov 2026"),
                )
            )
        ),
        DonatePreviewCase(
            "Mixed supporters",
            populated.copy(supporters = DonatePreviewFixtures.mixed)
        ),
        DonatePreviewCase(
            "Long list · Top",
            populated.copy(supporters = DonatePreviewFixtures.many)
        ),
        DonatePreviewCase(
            "Long list · Lower rows",
            populated.copy(supporters = DonatePreviewFixtures.many),
            firstVisibleItem = 12
        ),
    )

    /**
     * Named payment and acknowledgement states displayed in both application palettes.
     *
     * @author Dmitriy Moroz
     */
    override val values: Sequence<DonatePreviewCase> = cases.asSequence()

    /**
     * Identifies the tab, content state or retained list-position scenario.
     *
     * @param index Position in the ordered donation-state list.
     * @author Dmitriy Moroz
     */
    override fun getDisplayName(index: Int): String = cases[index].name
}
