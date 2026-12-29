import ar.com.cfbc.cantina.convention.libs
import ar.com.cfbc.cantina.convention.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.jvm.tasks.Jar
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.named
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/** MOD-9: las bibliotecas KMP que además usa el servidor. */
class KmpJvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply(libs.pluginId("cantina-kmp-library"))

        extensions.configure<KotlinMultiplatformExtension> {
            jvm {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }
        // Todos los módulos se llaman `domain`: con ese nombre solo, un jar pisaría al otro en la imagen del servidor.
        tasks.named<Jar>("jvmJar") {
            archiveBaseName.set(target.path.removePrefix(":").replace(':', '-'))
        }
    }
}
