import ar.com.cfbc.cantina.convention.libs
import ar.com.cfbc.cantina.convention.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

/** MOD-7: `:composeApp`, la biblioteca que arma la app y se exporta a iOS como framework `ComposeApp`. */
class CmpApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply(libs.pluginId("cantina-cmp-library"))

        extensions.configure<KotlinMultiplatformExtension> {
            targets.withType(KotlinNativeTarget::class.java).configureEach {
                binaries.framework {
                    baseName = "ComposeApp"
                    isStatic = true
                }
            }
        }
    }
}
