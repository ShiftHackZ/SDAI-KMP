import com.shifthackz.aisdv1.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Shares Koin binding assertions in the test source sets of modules that opt in.
 *
 * @author Dmitriy Moroz
 */
@Suppress("unused")
class DiTestsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
            val testSupport = rootProject.file("config/di-tests")
            val kotlinVersion = libs.findVersion("kotlin").get().requiredVersion
            val hasIosDiTest = fileTree("src/iosTest/kotlin") {
                include("**/IosDiModuleTest.kt")
            }.files.isNotEmpty()

            extensions.configure<KotlinMultiplatformExtension> {
                sourceSets.configureEach {
                    if (name == "androidUnitTest") {
                        kotlin.srcDir(testSupport.resolve("common"))
                        kotlin.srcDir(testSupport.resolve("android"))
                        dependencies { implementation(libs.findLibrary("test-junit").get()) }
                    } else if (name == "iosTest" && hasIosDiTest) {
                        kotlin.srcDir(testSupport.resolve("common"))
                        dependencies { implementation("org.jetbrains.kotlin:kotlin-test:$kotlinVersion") }
                    }
                }
            }
        }
    }
}
