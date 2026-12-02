package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection
import org.koin.core.scope.Scope

/**
 * Uses StoreKit tips as the sole payment mechanism on iOS.
 *
 * @author Dmitriy Moroz
 */
internal actual fun Scope.platformWaysToSupportSections(): Set<WaysToSupportSection> =
    setOf(WaysToSupportSection.TIP_JAR)
