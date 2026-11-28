package com.shifthackz.aisdv1.data.local

import com.shifthackz.aisdv1.data.core.dataSourceResultOf
import com.shifthackz.aisdv1.data.mappers.mapDomainToEntity
import com.shifthackz.aisdv1.data.mappers.mapEntityToDomain
import com.shifthackz.aisdv1.domain.datasource.DonationDataSource
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.storage.db.persistent.dao.DonationDao

/**
 * Reads and atomically saves complete Room revisions, returning storage failures to the caller.
 *
 * @param dao Transactional owner of the persistent donation snapshot.
 * @author Dmitriy Moroz
 */
internal class DonationLocalDataSource(private val dao: DonationDao) : DonationDataSource.Local {

    override suspend fun read(): Result<DonationCatalog?> = dataSourceResultOf {
        dao.read()?.mapEntityToDomain()
    }

    override suspend fun save(catalog: DonationCatalog): Result<Unit> = dataSourceResultOf {
        dao.replace(catalog.mapDomainToEntity())
    }
}
