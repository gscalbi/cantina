import ar.com.cfbc.cantina.convention.configureKotlinMultiplatform
import ar.com.cfbc.cantina.convention.configureStaticAnalysis
import ar.com.cfbc.cantina.convention.libs
import ar.com.cfbc.cantina.convention.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Biblioteca Kotlin Multiplatform para Android e iOS, sin Compose. */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply(libs.pluginId("kotlinMultiplatform"))
        pluginManager.apply(libs.pluginId("androidMultiplatformLibrary"))
        configureKotlinMultiplatform()
        configureStaticAnalysis()
    }
}
