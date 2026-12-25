package ar.com.cfbc.cantina.convention

import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String = findVersion(alias).get().requiredVersion

internal fun VersionCatalog.library(alias: String) = findLibrary(alias).get()

internal fun VersionCatalog.pluginId(alias: String): String = findPlugin(alias).get().get().pluginId

/** `:core:data` → `ar.com.cfbc.cantina.core.data` */
internal val Project.pathNamespace: String
    get() = "ar.com.cfbc.cantina" + path.replace(':', '.').lowercase()

/** Compose 1.13 pide compilar contra Android 37.1, una versión menor. */
internal fun CompileSdkSpec.cantinaCompileSdk(libs: VersionCatalog) {
    version = release(libs.version("projectCompileSdk").toInt()) {
        minorApiLevel = libs.version("projectCompileSdkMinor").toInt()
    }
}
