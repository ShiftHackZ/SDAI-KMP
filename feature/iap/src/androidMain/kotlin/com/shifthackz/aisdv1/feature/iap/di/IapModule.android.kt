package com.shifthackz.aisdv1.feature.iap.di

import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.NoOpIapGateway
import org.koin.dsl.module

/**
 * Binds unsupported billing without linking a billing SDK.
 *
 * @author Dmitriy Moroz
 */
internal actual fun platformIapModule() = module {
    single<IapGateway> { NoOpIapGateway() }
}
