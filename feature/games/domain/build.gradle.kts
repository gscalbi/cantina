import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

plugins {
    alias(libs.plugins.cantina.kmp.jvm.library)
}

kotlin {
    // Las pruebas juegan miles de partidas: sin optimizar, en el simulador no terminan a tiempo.
    iosSimulatorArm64 {
        binaries.test(listOf(NativeBuildType.RELEASE))
        testRuns.named("test") {
            setExecutionSourceFrom(binaries.getTest(NativeBuildType.RELEASE))
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
        }
    }
}
