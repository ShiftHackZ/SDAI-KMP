plugins {
    alias(libs.plugins.generic.kmp.library)
    alias(libs.plugins.generic.di.tests)
}

android {
    namespace = "com.shifthackz.aisdv1.feature.onnx"
}

kotlin {
    sourceSets {
        androidMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":domain"))
            implementation(libs.koin.core)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.microsoft.onnx.runtime.android)
        }
        androidUnitTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.mockk)
            implementation(libs.test.coroutines)
            implementation(libs.test.roboelectric)
        }
    }
}

configurations.configureEach {
    if (name.endsWith("UnitTestRuntimeClasspath")) {
        resolutionStrategy.dependencySubstitution {
            // Keep the ONNX version while loading native tensors on the host JVM.
            substitute(module("com.microsoft.onnxruntime:onnxruntime-android"))
                .using(module("com.microsoft.onnxruntime:onnxruntime:${libs.versions.onnx.get()}"))
        }
    }
}
