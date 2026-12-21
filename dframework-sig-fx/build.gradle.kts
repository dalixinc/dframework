plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Signature Manager for JavaFX: a DFramework plugin for checking a download's hash or its GPG signature"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-sig-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
