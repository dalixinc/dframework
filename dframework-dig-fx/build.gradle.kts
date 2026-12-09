plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DNS Dig for JavaFX: a DFramework plugin for running and explaining dig lookups"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-dig-core"))
    implementation(libs.atlantafx)   // its ToggleSwitch, until DFramework for JavaFX has its own
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
