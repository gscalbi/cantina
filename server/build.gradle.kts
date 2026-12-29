plugins {
    alias(libs.plugins.cantina.jvm.application)
    alias(libs.plugins.kotlinSerialization)
}

application {
    mainClass.set("ar.com.cfbc.cantina.server.ApplicationKt")
}

tasks.named<JavaExec>("run") {
    // JavaExec toma el entorno de esta invocación de Gradle, sin guardar claves en la configuration cache.
    notCompatibleWithConfigurationCache("The server reads the current environment at execution")
    val debugGoogleClientId = providers.gradleProperty("cantina.googleWebClientId")
    doFirst {
        val env = System.getenv()
        setEnvironment(env)
        if (env["CANTINA_PRODUCTION"].isNullOrBlank() || env["CANTINA_PRODUCTION"] == "false") {
            if (env["CANTINA_GOOGLE_CLIENT_ID"].isNullOrBlank() &&
                env["CANTINA_GOOGLE_CLIENT_ID_FILE"].isNullOrBlank()
            ) {
                environment("CANTINA_GOOGLE_CLIENT_ID", debugGoogleClientId.get())
            }
        }
    }
}

tasks.register<Sync>("containerLibs") {
    from(tasks.jar)
    from(configurations.runtimeClasspath) {
        exclude("embedded-postgres-binaries-*.jar")
    }
    into(layout.buildDirectory.dir("container/lib"))
}

dependencies {
    implementation(projects.feature.games.domain)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.auth)
    implementation(libs.nimbus.jose.jwt)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)
    implementation(libs.embedded.postgres)
    implementation(libs.postgresql)
    implementation(libs.logback.classic)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
}
