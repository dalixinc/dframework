plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DFramework for JavaFX (early): DStage, themes and DTextField"

// JavaFX jars are per platform. Pick this machine's, as the OpenJFX Gradle plugin would,
// unless -PjavafxPlatform=win (or mac, mac-aarch64, linux, linux-aarch64) asks for another.
// The release workflow uses that to make a JavaFX demo download for each system.
val javafxVersion: String = libs.versions.javafx.get()
val javafxPlatforms = listOf("linux", "linux-aarch64", "win", "mac", "mac-aarch64")
val javafxPlatform: String = providers.gradleProperty("javafxPlatform").orNull ?: System.getProperty("os.name").lowercase().let { os ->
    val arm = System.getProperty("os.arch") == "aarch64"
    when {
        os.contains("win") -> "win"
        os.contains("mac") -> if (arm) "mac-aarch64" else "mac"
        else -> if (arm) "linux-aarch64" else "linux"
    }
}
require(javafxPlatform in javafxPlatforms) { "javafxPlatform can be one of $javafxPlatforms, not $javafxPlatform" }

dependencies {
    for (module in listOf("base", "graphics", "controls")) {
        api("org.openjfx:javafx-$module:$javafxVersion:$javafxPlatform")
    }
    implementation(libs.atlantafx)
    // Validator, InputFilter, CloseAction and the rest of the shared logic.
    api(project(":dframework-core"))
}

// JavaFX's version is pinned for every module in buildSrc (dframework.java-conventions).
