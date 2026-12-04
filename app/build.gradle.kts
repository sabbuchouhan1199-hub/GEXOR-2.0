plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val gexorChannel = providers.gradleProperty("gexorChannel").orElse("development").get()
require(gexorChannel in setOf("development", "platform")) { "Unknown GEXOR distribution channel" }

android {
    sourceSets.named("main") {
        java.srcDir("src/$gexorChannel/java")
        res.srcDir("src/$gexorChannel/res")
        if (gexorChannel == "development") manifest.srcFile("src/development/AndroidManifest.xml")
    }
    if (gexorChannel == "development") sourceSets.named("androidTest") {
        java.srcDir("src/developmentAndroidTest/java")
    }
    namespace = "com.gexor.runtime"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.gexor.runtime"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("gexorVersionCode").orNull?.toInt() ?: 7
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionName = rootProject.file("VERSION").readText().trim().also {
            require(it.matches(Regex("1\\.(?:[0-9]|10)\\.(?:[0-9]|10)"))) { "Invalid V1 version; major changes require explicit approval" }
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}

tasks.register("exportRuntimeDependencies") {
    val report = layout.buildDirectory.file("reports/runtime-dependencies.txt")
    outputs.file(report)
    outputs.upToDateWhen { false }
    doLast {
        val modules = configurations.getByName("releaseRuntimeClasspath").incoming.resolutionResult.allComponents
            .mapNotNull { it.moduleVersion }.map { "${it.group}:${it.name}:${it.version}" }.distinct().sorted()
        report.get().asFile.apply { parentFile.mkdirs(); writeText(modules.joinToString("\n", postfix = "\n")) }
    }
}
