package com.shifthackz.aisdv1.storage.db.persistent.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Retains each payment network and its position, including disabled or empty groups.
 *
 * @param id Stable group identifier.
 * @param catalogId Owning singleton publication key.
 * @param position Zero-based publication order.
 * @param title Published group heading.
 * @param network Receiving network name, empty for non-crypto methods.
 * @param isEnabled Whether the publisher currently offers the group.
 * @author Dmitriy Moroz
 */
@Entity(
    tableName = "donation_groups",
    foreignKeys = [ForeignKey(
        entity = DonationCatalogEntity::class,
        parentColumns = ["id"], childColumns = ["catalogId"], onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("catalogId")],
)
data class DonationGroupEntity(
    @PrimaryKey val id: String,
    val catalogId: Int,
    val position: Int,
    val title: String,
    val network: String,
    val isEnabled: Boolean,
)
