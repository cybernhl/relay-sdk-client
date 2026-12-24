plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.spring)
    id("maven-publish")
}

// JVM-only Spring Boot starter: autoconfigure + properties + lifecycle.
// Depends on the KMP runtime's JVM variant; included only when the core
// sibling checkout (composite build) or published core artifacts exist.
dependencies {
    api(project(":client-api"))
    implementation(project(":client-runtime"))
    implementation(libs.kotlinx.coroutines.core)
    compileOnly(libs.spring.boot.autoconfigure)
    compileOnly(libs.spring.context)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.autoconfigure)
    testImplementation(libs.spring.context)
}

kotlin { jvmToolchain(17) }
