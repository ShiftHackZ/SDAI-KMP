package com.shifthackz.aisdv1.data.mappers

import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationAssetEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogSnapshot
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationGroupEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationOptionEntity

/**
 * Restores a complete catalog without interpreting availability or changing addresses.
 *
 * @receiver Consistent Room snapshot ordered within each group and destination.
 * @author Dmitriy Moroz
 */
internal fun DonationCatalogSnapshot.mapEntityToDomain(): DonationCatalog {
    val optionsByGroup = options.groupBy { it.groupId }
    val assetsByOption = assets.groupBy { it.optionId }
    return DonationCatalog(
        schemaVersion = catalog.schemaVersion,
        groups = groups.map { group ->
            DonationGroup(
                id = group.id,
                title = group.title,
                network = group.network,
                isEnabled = group.isEnabled,
                options = optionsByGroup[group.id].orEmpty().map { option ->
                    DonationOption(
                        id = option.id,
                        kind = DonationOptionKind.fromKey(option.kind),
                        label = option.label,
                        address = option.address,
                        url = option.url,
                        assets = assetsByOption[option.id].orEmpty().map { asset ->
                            DonationAsset(symbol = asset.symbol, icon = asset.icon)
                        },
                    )
                },
            )
        },
    )
}

/**
 * Converts the complete publication to related Room rows for atomic replacement.
 * Empty and disabled groups and future icon keys remain part of the snapshot.
 * Unsupported payment kinds are stored using the domain enum's unknown key.
 *
 * @receiver Published catalog in its original display order.
 * @author Dmitriy Moroz
 */
internal fun DonationCatalog.mapDomainToEntity(): DonationCatalogSnapshot = DonationCatalogSnapshot(
    catalog = DonationCatalogEntity(id = 1, schemaVersion = schemaVersion),
    groups = groups.mapIndexed { position, group ->
        DonationGroupEntity(group.id, 1, position, group.title, group.network, group.isEnabled)
    },
    options = groups.flatMap { group ->
        group.options.mapIndexed { position, option ->
            DonationOptionEntity(
                option.id,
                group.id,
                position,
                option.kind.key,
                option.label,
                option.address,
                option.url
            )
        }
    },
    assets = groups.flatMap { group ->
        group.options.flatMap { option ->
            option.assets.mapIndexed { position, asset ->
                DonationAssetEntity(option.id, asset.symbol, position, asset.icon)
            }
        }
    },
)
