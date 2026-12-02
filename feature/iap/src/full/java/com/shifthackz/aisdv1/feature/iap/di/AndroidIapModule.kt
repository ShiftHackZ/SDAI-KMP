package com.shifthackz.aisdv1.feature.iap.di

import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.NoOpIapGateway
import org.koin.dsl.module

/**
 * Keeps billing unavailable for the sideloaded FULL distribution.
 *
 * @author Dmitriy Moroz
 */
internal fun androidIapModule() = module {
    single<IapGateway> { NoOpIapGateway() }
}
