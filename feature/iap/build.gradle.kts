import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.generic.kmp.library)
    alias(libs.plugins.generic.di.tests)
}

android { namespace = "com.shifthackz.aisdv1.feature.iap" }

kotlin {
    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "AiSdIap"
            isStatic = true
            export(project(":domain"))
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            implementation(libs.koin.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.test.coroutines)
        }
        iosMain.dependencies {
            implementation(project(":core:common"))
        }
        androidUnitTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}
