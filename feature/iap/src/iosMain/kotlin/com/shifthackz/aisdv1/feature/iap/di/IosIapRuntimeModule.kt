package com.shifthackz.aisdv1.feature.iap.di

import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.IosIapRuntime
import org.koin.core.Koin
import org.koin.dsl.module

/**
 * Installs StoreKit and starts observation before the first donation screen can resolve.
 *
 * @param koin Application graph created by the composition root.
 * @param runtime Host-owned StoreKit adapter.
 * @author Dmitriy Moroz
 */
fun installIosIapRuntime(koin: Koin, runtime: IosIapRuntime) {
    koin.loadModules(listOf(module { single<IosIapRuntime> { runtime } }))
    koin.get<IapGateway>()
}
