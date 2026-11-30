plugins {
    alias(libs.plugins.generic.kmp.library)
    alias(libs.plugins.generic.di.tests)
}

android {
    namespace = "com.shifthackz.aisdv1.core.notification"
    testOptions.unitTests.isIncludeAndroidResources = true
}

kotlin {
    sourceSets {
        androidMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(libs.koin.core)
            implementation(libs.koin.android)
            implementation(libs.androidx.core)
        }

        androidUnitTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.roboelectric)
        }
    }
}
