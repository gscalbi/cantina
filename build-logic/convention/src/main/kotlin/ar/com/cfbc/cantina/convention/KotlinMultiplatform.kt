package ar.com.cfbc.cantina.convention

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal fun Project.configureKotlinMultiplatform() {
    extensions.configure<KotlinMultiplatformExtension> {
        (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget> {
            namespace = pathNamespace
            compileSdk { cantinaCompileSdk(libs) }
            minSdk = libs.version("projectMinSdk").toInt()
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
            }
            withHostTest {}
        }
        iosArm64()
        iosSimulatorArm64()

        sourceSets.commonTest.dependencies {
            implementation(libs.library("kotlin-test"))
            implementation(libs.library("assertk"))
            implementation(libs.library("kotlinx-coroutines-test"))
        }
    }
}
