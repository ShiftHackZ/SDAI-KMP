package com.shifthackz.aisdv1.storage.db.persistent.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationAssetEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationCatalogSnapshot
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationGroupEntity
import com.shifthackz.aisdv1.storage.db.persistent.entity.DonationOptionEntity

/**
 * Reads and replaces complete donation revisions without mixing publication generations.
 *
 * @author Dmitriy Moroz
 */
@Dao
abstract class DonationDao {
    /**
     * Reads one consistent revision, or null before the first successful save.
     *
     * @author Dmitriy Moroz
     */
    @Transaction
    open suspend fun read(): DonationCatalogSnapshot? {
        val catalog = readCatalog() ?: return null
        return DonationCatalogSnapshot(catalog, readGroups(), readOptions(), readAssets())
    }

    /**
     * Replaces all catalog rows atomically; any insertion failure rolls back the previous revision.
     *
     * @param snapshot Complete published catalog with singleton catalog key 1.
     * @author Dmitriy Moroz
     */
    @Transaction
    open suspend fun replace(snapshot: DonationCatalogSnapshot) {
        deleteCatalog()
        insertCatalog(snapshot.catalog)
        insertGroups(snapshot.groups)
        insertOptions(snapshot.options)
        insertAssets(snapshot.assets)
    }

    /**
     * Reads the publication marker inside the snapshot transaction.
     *
     * @author Dmitriy Moroz
     */
    @Query("SELECT * FROM donation_catalog WHERE id = 1")
    protected abstract suspend fun readCatalog(): DonationCatalogEntity?

    /**
     * Reads network groups in publication order.
     *
     * @author Dmitriy Moroz
     */
    @Query("SELECT * FROM donation_groups ORDER BY position")
    protected abstract suspend fun readGroups(): List<DonationGroupEntity>

    /**
     * Reads destinations in stable order within each group.
     *
     * @author Dmitriy Moroz
     */
    @Query("SELECT * FROM donation_options ORDER BY groupId, position")
    protected abstract suspend fun readOptions(): List<DonationOptionEntity>

    /**
     * Reads currencies in stable order within each destination.
     *
     * @author Dmitriy Moroz
     */
    @Query("SELECT * FROM donation_assets ORDER BY optionId, position")
    protected abstract suspend fun readAssets(): List<DonationAssetEntity>

    /**
     * Clears the previous marker and cascades deletion only through its donation rows.
     *
     * @author Dmitriy Moroz
     */
    @Query("DELETE FROM donation_catalog")
    protected abstract suspend fun deleteCatalog()

    /**
     * Inserts the replacement marker, including for a publication without groups.
     *
     * @param catalog Singleton marker for the new revision.
     * @author Dmitriy Moroz
     */
    @Insert
    protected abstract suspend fun insertCatalog(catalog: DonationCatalogEntity)

    /**
     * Inserts all network groups inside the replacement transaction.
     *
     * @param groups Published group rows in display order.
     * @author Dmitriy Moroz
     */
    @Insert
    protected abstract suspend fun insertGroups(groups: List<DonationGroupEntity>)

    /**
     * Inserts destinations after their owning groups.
     *
     * @param options Published choices, including unsupported payment kinds.
     * @author Dmitriy Moroz
     */
    @Insert
    protected abstract suspend fun insertOptions(options: List<DonationOptionEntity>)

    /**
     * Inserts currencies after their owning destinations.
     *
     * @param assets Published currencies and icon keys in display order.
     * @author Dmitriy Moroz
     */
    @Insert
    protected abstract suspend fun insertAssets(assets: List<DonationAssetEntity>)
}
