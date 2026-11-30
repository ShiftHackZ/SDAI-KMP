plugins {
    alias(libs.plugins.generic.kmp.compose)
    alias(libs.plugins.generic.di.tests)
}

android {
    namespace = "com.shifthackz.aisdv1.presentation.benchmark"
    testOptions.unitTests.isIncludeAndroidResources = true
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:localization"))
            implementation(project(":core:ui"))
            implementation(project(":domain"))
            implementation(project(":presentation:components"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.animation)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.koin.core)
        }

        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui.tooling.preview)
            implementation(libs.androidx.compose.ui.tooling)
            implementation(libs.koin.android)
        }

        androidUnitTest.dependencies {
            implementation(libs.androidx.lifecycle.viewmodel.core)
            implementation(libs.test.coroutines)
            implementation(libs.test.junit)
            implementation(libs.test.mockk)
            implementation(libs.test.roboelectric)
            implementation(libs.test.compose.junit)
            implementation(libs.test.compose.manifest)
        }
    }
}

// Reports describe compiler stability/skipping decisions; they do not measure frame performance.
composeCompiler {
    if (providers.gradleProperty("sdaiComposeReports").orNull == "true") {
        metricsDestination.set(layout.buildDirectory.dir("compose-metrics"))
        reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
    }
}
