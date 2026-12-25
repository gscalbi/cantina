import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * `verifyAll`: lo mismo que corre el CI en Linux. ktlint, detekt, Android lint y pruebas (vía `check` de cada
 * módulo) más el APK debug.
 */
class RootConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        tasks.register("verifyAll") {
            group = "verification"
            description = "ktlint, detekt, lint, pruebas de la app y del servidor y APK debug."
            dependsOn(subprojects.filter { it.buildFile.exists() }.map { "${it.path}:check" })
            dependsOn(":androidApp:assembleDebug")
        }
    }
}
