package com.shifthackz.aisdv1.domain.repository

import com.shifthackz.aisdv1.domain.entity.DonationCatalog

/**
 * Provides independent access to published and persistent payment catalog revisions.
 * Cancellation and fatal errors propagate from all operations.
 *
 * @author Dmitriy Moroz
 */
interface DonationRepository {
    /**
     * Downloads the typed catalog or returns a transport or decoding failure.
     *
     * @author Dmitriy Moroz
     */
    suspend fun fetch(): Result<DonationCatalog>

    /**
     * Returns null before the first save, a saved catalog (which may be empty), or a storage failure.
     *
     * @author Dmitriy Moroz
     */
    suspend fun readCache(): Result<DonationCatalog?>

    /**
     * Replaces the complete snapshot atomically or returns the storage failure.
     *
     * @param catalog Published catalog including disabled and unsupported choices.
     * @author Dmitriy Moroz
     */
    suspend fun writeCache(catalog: DonationCatalog): Result<Unit>
}
