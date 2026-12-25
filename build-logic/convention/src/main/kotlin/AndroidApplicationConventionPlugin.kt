import ar.com.cfbc.cantina.convention.cantinaCompileSdk
import ar.com.cfbc.cantina.convention.configureStaticAnalysis
import ar.com.cfbc.cantina.convention.libs
import ar.com.cfbc.cantina.convention.pluginId
import ar.com.cfbc.cantina.convention.version
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** MOD-7: la app Android, separada de `:composeApp`. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply(libs.pluginId("androidApplication"))
        pluginManager.apply(libs.pluginId("composeCompiler"))

        extensions.configure<ApplicationExtension> {
            namespace = libs.version("projectApplicationId")
            compileSdk { cantinaCompileSdk(libs) }
            defaultConfig {
                applicationId = libs.version("projectApplicationId")
                minSdk = libs.version("projectMinSdk").toInt()
                targetSdk = libs.version("projectTargetSdk").toInt()
                versionCode = libs.version("projectVersionCode").toInt()
                versionName = libs.version("projectVersionName")
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            buildFeatures {
                compose = true
            }
            lint {
                warningsAsErrors = false
                abortOnError = true
            }
        }
        extensions.configure<KotlinAndroidProjectExtension> {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
            }
        }
        configureStaticAnalysis()
    }
}
