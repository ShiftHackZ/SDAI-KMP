package com.shifthackz.aisdv1.storage.db.persistent.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Keeps accepted currency labels and icon identifiers in their published order.
 *
 * @param optionId Owning payment destination.
 * @param symbol Currency ticker unique within the destination.
 * @param position Zero-based currency position.
 * @param icon Bundled vector lookup key; unknown keys remain stored.
 * @author Dmitriy Moroz
 */
@Entity(
    tableName = "donation_assets",
    primaryKeys = ["optionId", "symbol"],
    foreignKeys = [ForeignKey(
        entity = DonationOptionEntity::class,
        parentColumns = ["id"], childColumns = ["optionId"], onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("optionId")],
)
data class DonationAssetEntity(
    val optionId: String,
    val symbol: String,
    val position: Int,
    val icon: String
)
