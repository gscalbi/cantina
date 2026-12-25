import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING

plugins {
    alias(libs.plugins.cantina.kmp.library)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.buildkonfig)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
            api(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
        }
    }
}

buildkonfig {
    packageName = "ar.com.cfbc.cantina.core.data"
    defaultConfigs {
        buildConfigField(STRING, "API_BASE_URL", providers.gradleProperty("cantina.apiBaseUrl").get())
        buildConfigField(STRING, "GOOGLE_WEB_CLIENT_ID", providers.gradleProperty("cantina.googleWebClientId").get())
    }
}
