package com.shifthackz.aisdv1.data.mappers

import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.network.model.DonationCatalogRaw

/**
 * Converts the typed publication without rejecting schema versions or filtering future payment kinds.
 * Publication order, network names and receiving addresses are preserved exactly.
 *
 * @receiver Decoded website catalog.
 * @author Dmitriy Moroz
 */
internal fun DonationCatalogRaw.mapRawToDomain(): DonationCatalog = DonationCatalog(
    schemaVersion = schemaVersion,
    groups = groups.map { group ->
        DonationGroup(
            id = group.id,
            title = group.title,
            network = group.network,
            isEnabled = group.isEnabled,
            options = group.options.map { option ->
                DonationOption(
                    id = option.id,
                    kind = DonationOptionKind.fromKey(option.kind),
                    label = option.label,
                    address = option.address,
                    url = option.url,
                    assets = option.assets.map { asset ->
                        DonationAsset(symbol = asset.symbol, icon = asset.icon)
                    },
                )
            },
        )
    },
)
