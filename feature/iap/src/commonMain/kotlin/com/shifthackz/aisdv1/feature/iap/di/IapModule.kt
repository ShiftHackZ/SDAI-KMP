package com.shifthackz.aisdv1.feature.iap.di

import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Installs the platform store adapter behind the shared domain contract.
 *
 * @author Dmitriy Moroz
 */
val iapModule = module { includes(platformIapModule()) }

/**
 * Selects the native store implementation without exposing native types to domain consumers.
 *
 * @author Dmitriy Moroz
 */
internal expect fun platformIapModule(): Module
