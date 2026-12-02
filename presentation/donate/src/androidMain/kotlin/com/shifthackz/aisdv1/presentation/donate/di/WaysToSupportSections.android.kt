package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection
import org.koin.core.scope.Scope

/**
 * Adds native tips only for the distribution with a Google Play product catalog.
 *
 * @author Dmitriy Moroz
 */
internal actual fun Scope.platformWaysToSupportSections(): Set<WaysToSupportSection> =
    when (get<BuildInfoProvider>().type) {
        BuildType.PLAY -> setOf(WaysToSupportSection.TIP_JAR, WaysToSupportSection.BACKEND_OPTIONS)
        BuildType.FULL, BuildType.FOSS -> setOf(WaysToSupportSection.BACKEND_OPTIONS)
    }
