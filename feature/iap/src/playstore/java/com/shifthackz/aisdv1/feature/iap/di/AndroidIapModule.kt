package com.shifthackz.aisdv1.feature.iap.di

import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.PlayIapGateway
import org.koin.android.ext.koin.androidApplication
import org.koin.dsl.module

/**
 * Starts the Play purchase observer with the application so settlement does not depend on opening Donate.
 *
 * @author Dmitriy Moroz
 */
internal fun androidIapModule() = module {
    single<IapGateway>(createdAtStart = true) { PlayIapGateway(androidApplication(), get()) }
}
