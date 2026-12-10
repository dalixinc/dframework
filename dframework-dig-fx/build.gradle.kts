plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DNS Dig for JavaFX: a DFramework plugin for running and explaining dig lookups"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-dig-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
