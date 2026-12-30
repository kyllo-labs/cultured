import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    application
}

group = "com.kyllo.cultured"
version = "0.0.1"

repositories {
    mavenCentral()
}

val ktorVersion = "3.6.3"
val flywayVersion = "13.15.0"

dependencies {
    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-jackson:$ktorVersion")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.23.1")
    implementation("org.flywaydb:flyway-core:$flywayVersion")
    implementation("org.flywaydb:flyway-database-postgresql:$flywayVersion")
    implementation("org.postgresql:postgresql:42.7.15")
    implementation("ch.qos.logback:logback-classic:1.5.18")

    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host:$ktorVersion")
    testImplementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
    testImplementation("io.ktor:ktor-client-java:$ktorVersion")
    testImplementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.23.1")
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
    }
}

application {
    mainClass.set("com.kyllo.cultured.ApplicationKt")
}

tasks.test {
    useJUnitPlatform()
    // Integration tests use ONLY CULTURED_TEST_DB (m1-brief); scrub DATABASE_URL so
    // nothing can reach the environment's (another project's) DB. They run only when
    // both vars are set (CULTURED_INTEGRATION=1 otherwise silently skips them).
    environment("DATABASE_URL", "")
    System.getenv("CULTURED_TEST_DB")?.let {
        environment("CULTURED_TEST_DB", it)
        environment("CULTURED_INTEGRATION", "1")
    }
}
