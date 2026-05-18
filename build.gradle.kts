plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

group = "com.example"
version = "1.0.0"

application {
    mainClass.set("io.ktor.server.netty.EngineMain")
}

kotlin {
    jvmToolchain(21)
}

dependencies {

    // ---------------- KTOR CORE ----------------
    implementation(ktorLibs.server.core)
    implementation(ktorLibs.server.netty)
    implementation(ktorLibs.server.callLogging)
    implementation(ktorLibs.server.config.yaml)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.server.cors)
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.server.websockets)

    // Auth
    implementation(ktorLibs.server.auth)
    implementation("io.ktor:ktor-server-auth-jwt-jvm:3.4.0")
    implementation("io.ktor:ktor-server-status-pages-jvm:3.4.0")

    // Swagger / OpenAPI (optional)
    implementation(ktorLibs.server.swagger)
    implementation(ktorLibs.server.routingOpenapi)
    // Jackson: convert YAML -> JSON so we can expose /v2/api-docs (JSON)
    implementation("com.fasterxml.jackson.core:jackson-databind:2.15.4")
    implementation("com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.15.4")

    // ---------------- LOGGING (FIXED) ----------------
    implementation("ch.qos.logback:logback-classic:1.5.21")
    // SLF4J API required at runtime (LoggerFactory)
    implementation("org.slf4j:slf4j-api:2.0.17")

    // ---------------- SECURITY ----------------
    implementation("at.favre.lib:bcrypt:0.10.2")

    // ---------------- KOIN ----------------
    implementation(libs.koin.ktor)
    implementation("io.insert-koin:koin-logger-slf4j:4.2.0")

    // ---------------- DATABASE ----------------
    implementation(libs.exposed.core)
    implementation(libs.exposed.dao)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.java.time)

    implementation(libs.hikari)
    implementation("com.h2database:h2:2.4.240")
    implementation(libs.postgresql)

    // ---------------- REDIS ----------------
    implementation(libs.jedis)

    // ---------------- TEST ----------------
    testImplementation(kotlin("test"))
    testImplementation(ktorLibs.server.testHost)
}