package com.shifthackz.aisdv1.feature.iap.di

import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.IosIapGateway
import org.koin.dsl.module

/**
 * Binds the explicitly installed native store runtime.
 *
 * @author Dmitriy Moroz
 */
internal actual fun platformIapModule() = module {
    single<IapGateway> { IosIapGateway(get(), get()) }
}
