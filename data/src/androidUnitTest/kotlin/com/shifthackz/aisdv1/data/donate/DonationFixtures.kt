package com.shifthackz.aisdv1.data.donate

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.network.model.DonationAssetRaw
import com.shifthackz.aisdv1.network.model.DonationCatalogRaw
import com.shifthackz.aisdv1.network.model.DonationGroupRaw
import com.shifthackz.aisdv1.network.model.DonationOptionRaw
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationAssetEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogSnapshot
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationGroupEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationOptionEntity

/**
 * Matching transport, domain and Room revisions with optional fields, ordered assets and a disabled group.
 *
 * @author Dmitriy Moroz
 */
internal object DonationFixtures {
    val raw = DonationCatalogRaw(
        17, listOf(
            DonationGroupRaw(
                "base", "Base", "Base", true, listOf(
                    DonationOptionRaw(
                        "wallet", "crypto", "ETH / USDC", "0xExactAddress", null,
                        listOf(
                            DonationAssetRaw("ETH", "eth"),
                            DonationAssetRaw("USDC", "future-icon")
                        )
                    ),
                    DonationOptionRaw(
                        "link",
                        "link",
                        "Support",
                        null,
                        "https://example.com/support",
                        emptyList()
                    ),
                )
            ),
            DonationGroupRaw("retired", "Retired", "", false, emptyList()),
        )
    )
    val catalog = DonationCatalog(
        17, listOf(
            DonationGroup(
                "base", "Base", "Base", true, listOf(
                    DonationOption(
                        "wallet", DonationOptionKind.CRYPTO, "ETH / USDC", "0xExactAddress", null,
                        listOf(DonationAsset("ETH", "eth"), DonationAsset("USDC", "future-icon"))
                    ),
                    DonationOption(
                        "link",
                        DonationOptionKind.LINK,
                        "Support",
                        null,
                        "https://example.com/support",
                        emptyList()
                    ),
                )
            ),
            DonationGroup("retired", "Retired", "", false, emptyList()),
        )
    )
    val snapshot = DonationCatalogSnapshot(
        DonationCatalogEntity(1, 17),
        listOf(
            DonationGroupEntity("base", 1, 0, "Base", "Base", true),
            DonationGroupEntity("retired", 1, 1, "Retired", "", false)
        ),
        listOf(
            DonationOptionEntity(
                "wallet",
                "base",
                0,
                "crypto",
                "ETH / USDC",
                "0xExactAddress",
                null
            ),
            DonationOptionEntity(
                "link",
                "base",
                1,
                "link",
                "Support",
                null,
                "https://example.com/support"
            )
        ),
        listOf(
            DonationAssetEntity("wallet", "ETH", 0, "eth"),
            DonationAssetEntity("wallet", "USDC", 1, "future-icon")
        ),
    )
}
