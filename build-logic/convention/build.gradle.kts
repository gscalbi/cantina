plugins {
    `kotlin-dsl`
}

group = "ar.com.cfbc.cantina.buildlogic"

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.composeMultiplatform.gradlePlugin)
    compileOnly(libs.detekt.gradlePlugin)
    compileOnly(libs.ktlint.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = libs.plugins.cantina.kmp.library.get().pluginId
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("kmpJvmLibrary") {
            id = libs.plugins.cantina.kmp.jvm.library.get().pluginId
            implementationClass = "KmpJvmLibraryConventionPlugin"
        }
        register("cmpLibrary") {
            id = libs.plugins.cantina.cmp.library.get().pluginId
            implementationClass = "CmpLibraryConventionPlugin"
        }
        register("cmpApplication") {
            id = libs.plugins.cantina.cmp.application.get().pluginId
            implementationClass = "CmpApplicationConventionPlugin"
        }
        register("androidApplication") {
            id = libs.plugins.cantina.android.application.get().pluginId
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("jvmApplication") {
            id = libs.plugins.cantina.jvm.application.get().pluginId
            implementationClass = "JvmApplicationConventionPlugin"
        }
        register("root") {
            id = libs.plugins.cantina.root.get().pluginId
            implementationClass = "RootConventionPlugin"
        }
    }
}
