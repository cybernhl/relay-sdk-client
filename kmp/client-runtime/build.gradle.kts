plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    id("maven-publish")
    if (System.getenv("RELAY_ANDROID") == "1") {
        alias(libs.plugins.android.library)
    }
}
kotlin {
    jvm()
    if (System.getenv("RELAY_ANDROID") == "1") {
        androidTarget { publishLibraryVariants("release") }
    }
    iosX64(); iosArm64(); iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            api(project(":client-api"))
            api("com.cybernhl.relay:envelope:0.2.0-SNAPSHOT")
            api("com.cybernhl.relay:crypto:0.2.0-SNAPSHOT")
            api("com.cybernhl.relay:session:0.2.0-SNAPSHOT")
            api("com.cybernhl.relay:transport:0.2.0-SNAPSHOT")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmMain.dependencies { implementation(libs.ktor.client.cio) }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
        if (System.getenv("RELAY_ANDROID") == "1") {
            androidMain.dependencies { implementation(libs.ktor.client.cio) }
        }
    }
}
if (System.getenv("RELAY_ANDROID") == "1") {
    extensions.configure<com.android.build.gradle.LibraryExtension>("android") { namespace = "com.cybernhl.relay.client.runtime"; compileSdk = 34; defaultConfig { minSdk = 24 } }
}
