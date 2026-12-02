package com.shifthackz.aisdv1.feature.iap.di

import org.koin.dsl.module

/**
 * Includes only the billing bindings compiled into the current Android distribution.
 *
 * @author Dmitriy Moroz
 */
internal actual fun platformIapModule() = module {
    includes(androidIapModule())
}
