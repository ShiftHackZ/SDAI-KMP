package com.shifthackz.aisdv1.data.repository

import com.shifthackz.aisdv1.domain.datasource.DonationDataSource
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.repository.DonationRepository

/**
 * Delegates catalog operations without selecting recovery or suppressing source failures.
 *
 * @param remoteSource Downloads the typed publication.
 * @param localSource Reads and atomically replaces the Room snapshot.
 * @author Dmitriy Moroz
 */
internal class DonationRepositoryImpl(
    private val remoteSource: DonationDataSource.Remote,
    private val localSource: DonationDataSource.Local,
) : DonationRepository {

    override suspend fun fetch(): Result<DonationCatalog> = remoteSource.fetch()

    override suspend fun readCache(): Result<DonationCatalog?> = localSource.read()

    override suspend fun writeCache(catalog: DonationCatalog): Result<Unit> =
        localSource.save(catalog)
}
