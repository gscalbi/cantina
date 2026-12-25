package ar.com.cfbc.cantina.convention

import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jlleitschuh.gradle.ktlint.KtlintExtension

/** STY-1: ktlint con la configuración de `.editorconfig` y detekt sobre la configuración por defecto. */
internal fun Project.configureStaticAnalysis() {
    pluginManager.apply(libs.pluginId("ktlint"))
    pluginManager.apply(libs.pluginId("detekt"))

    extensions.configure<KtlintExtension> {
        version.set(libs.version("ktlint"))
        filter {
            exclude { it.file.invariantSeparatorsPath.contains("/build/") }
        }
    }
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        parallel.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    }
    // Lo generado (recursos de Compose, BuildKonfig) no se revisa.
    tasks.withType<Detekt>().configureEach {
        exclude { it.file.invariantSeparatorsPath.contains("/build/") }
    }
    // En KMP la tarea `detekt` no tiene fuentes: el análisis va por source set y `check` no lo incluye solo.
    tasks.named("check") {
        dependsOn(tasks.withType<Detekt>().matching { it.name.endsWith("SourceSet") })
    }
}
