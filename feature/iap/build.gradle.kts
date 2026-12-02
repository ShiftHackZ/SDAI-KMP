import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    alias(libs.plugins.generic.kmp.library)
    alias(libs.plugins.generic.flavors)
    alias(libs.plugins.generic.di.tests)
}

android { namespace = "com.shifthackz.aisdv1.feature.iap" }

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            implementation(project(":core:common"))
            implementation(libs.koin.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.test.coroutines)
        }
        androidUnitTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}

dependencies {
    "playstoreImplementation"(libs.google.play.billing)
    "playstoreImplementation"(libs.koin.android)
    "testPlaystoreImplementation"(libs.test.mockk)
    "testPlaystoreImplementation"(libs.test.roboelectric)
}

// Run coverage for every IAP variant. Only the primary variant enters the aggregate.
tasks.matching { it.name == "ciCoverage" }.configureEach {
    dependsOn(tasks.withType<JacocoReport>())
}
