plugins {
    alias(libs.plugins.cantina.jvm.application)
}

application {
    mainClass.set("ar.com.cfbc.cantina.server.ApplicationKt")
}

dependencies {
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.logback.classic)
    testImplementation(libs.ktor.server.test.host)
}
