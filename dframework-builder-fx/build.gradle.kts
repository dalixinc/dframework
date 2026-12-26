plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Cartridge Builder for JavaFX: drag DFramework's widgets onto a page, wire them to a SQL or REST connector, and try the Cartridge straight away"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-builder-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
