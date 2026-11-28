package com.shifthackz.aisdv1.storage.db.persistent.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Marks a complete cached publication, distinguishing an empty catalog from no saved revision.
 *
 * @param id Singleton key; every catalog revision uses 1.
 * @param schemaVersion Format metadata supplied by the publisher.
 * @author Dmitriy Moroz
 */
@Entity(tableName = "donation_catalog")
data class DonationCatalogEntity(@PrimaryKey val id: Int, val schemaVersion: Int)
