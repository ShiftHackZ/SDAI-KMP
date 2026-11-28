package com.shifthackz.aisdv1.storage.db.persistent.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Stores one destination without interpreting payment availability or currency support.
 *
 * @param id Globally unique payment choice identifier.
 * @param groupId Owning network group.
 * @param position Zero-based position within the group.
 * @param kind Published payment discriminator, including future kinds.
 * @param label Published destination label.
 * @param address Exact receiving address, null for provider links.
 * @param url Published HTTPS provider destination, null for crypto.
 * @author Dmitriy Moroz
 */
@Entity(
    tableName = "donation_options",
    foreignKeys = [ForeignKey(
        entity = DonationGroupEntity::class,
        parentColumns = ["id"], childColumns = ["groupId"], onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("groupId")],
)
data class DonationOptionEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val position: Int,
    val kind: String,
    val label: String,
    val address: String?,
    val url: String?,
)
