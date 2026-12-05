plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
val gexorChannel = providers.gradleProperty("gexorChannel").orElse("development").get()
require(gexorChannel in setOf("development", "platform")) { "Unknown GEXOR distribution channel" }

android {
    sourceSets.named("main") {
        kotlin.directories.add("src/$gexorChannel/java")
        res.directories.add("src/$gexorChannel/res")
        if (gexorChannel == "development") manifest.srcFile("src/development/AndroidManifest.xml")
    }
    if (gexorChannel == "development") sourceSets.named("androidTest") {
        kotlin.directories.add("src/developmentAndroidTest/java")
    }
    namespace = "com.gexor.runtime"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "com.gexor.runtime"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("gexorVersionCode").orNull?.toInt() ?: 7
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionName = rootProject.file("VERSION").readText().trim().also {
            require(it.matches(Regex("1\\.(?:[0-9]|10)\\.(?:[0-9]|10)"))) { "Invalid V1 version; major changes require explicit approval" }
        }
    }
    lint { warningsAsErrors = true }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("androidx.core:core-splashscreen:1.2.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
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
