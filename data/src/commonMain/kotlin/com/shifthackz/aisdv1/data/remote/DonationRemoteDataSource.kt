package com.shifthackz.aisdv1.data.remote

import com.shifthackz.aisdv1.data.core.dataSourceResultOf
import com.shifthackz.aisdv1.data.mappers.mapRawToDomain
import com.shifthackz.aisdv1.domain.datasource.DonationDataSource
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.network.api.sdai.SdaiAppApi

/**
 * Downloads the typed payment publication and reports transport or decoding failures.
 *
 * @param api Application metadata transport.
 * @author Dmitriy Moroz
 */
internal class DonationRemoteDataSource(private val api: SdaiAppApi) : DonationDataSource.Remote {

    override suspend fun fetch(): Result<DonationCatalog> = dataSourceResultOf {
        api.fetchDonationOptions().mapRawToDomain()
    }
}
