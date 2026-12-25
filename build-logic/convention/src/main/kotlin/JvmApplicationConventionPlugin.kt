import ar.com.cfbc.cantina.convention.configureStaticAnalysis
import ar.com.cfbc.cantina.convention.library
import ar.com.cfbc.cantina.convention.libs
import ar.com.cfbc.cantina.convention.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

/** Aplicación Kotlin para la JVM: el servidor. */
class JvmApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply(libs.pluginId("kotlinJvm"))
        pluginManager.apply("application")
        configureStaticAnalysis()

        dependencies {
            add("testImplementation", libs.library("kotlin-test"))
            add("testImplementation", libs.library("assertk"))
        }
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
        }
    }
}
