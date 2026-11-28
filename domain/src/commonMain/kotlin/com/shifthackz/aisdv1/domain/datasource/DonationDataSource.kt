package com.shifthackz.aisdv1.domain.datasource

import com.shifthackz.aisdv1.domain.entity.DonationCatalog

/**
 * Retrieves the published payment catalog and persists complete revisions independently.
 *
 * @author Dmitriy Moroz
 */
sealed interface DonationDataSource {
    /**
     * Downloads typed catalogs from the public metadata service.
     *
     * @author Dmitriy Moroz
     */
    interface Remote : DonationDataSource {
        /**
         * Returns the published catalog or a transport or decoding failure.
         * Cancellation and fatal errors propagate.
         *
         * @author Dmitriy Moroz
         */
        suspend fun fetch(): Result<DonationCatalog>
    }

    /**
     * Retains the last complete catalog across application launches.
     *
     * @author Dmitriy Moroz
     */
    interface Local : DonationDataSource {
        /**
         * Returns the saved revision, including a successfully published empty catalog, or null before the first save.
         * Storage failures are returned; cancellation and fatal errors propagate.
         *
         * @author Dmitriy Moroz
         */
        suspend fun read(): Result<DonationCatalog?>

        /**
         * Replaces the complete snapshot atomically, including disabled groups and unknown payment kinds.
         *
         * @param catalog Published catalog in its original display order.
         * @author Dmitriy Moroz
         */
        suspend fun save(catalog: DonationCatalog): Result<Unit>
    }
}
