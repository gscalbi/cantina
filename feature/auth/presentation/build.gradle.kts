import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING

plugins {
    alias(libs.plugins.cantina.cmp.library)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.buildkonfig)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.presentation)
            implementation(projects.core.designsystem)
            api(projects.feature.auth.domain)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.navigation.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.viewmodel.savedstate)
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
        }
        androidMain.dependencies {
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.play.services.auth)
            implementation(libs.googleid)
        }
    }
}

compose.resources {
    packageOfResClass = "ar.com.cfbc.cantina.feature.auth.presentation.generated.resources"
}

buildkonfig {
    packageName = "ar.com.cfbc.cantina.feature.auth.presentation"
    defaultConfigs {
        buildConfigField(STRING, "GOOGLE_WEB_CLIENT_ID", providers.gradleProperty("cantina.googleWebClientId").get())
    }
}
