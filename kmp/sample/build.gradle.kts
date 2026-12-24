plugins { kotlin("jvm"); application }
dependencies {
    implementation(project(":client-runtime"))
    implementation(libs.kotlinx.coroutines.core)
}
application { mainClass.set("MainKt") }
