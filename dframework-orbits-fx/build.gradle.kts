plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Orbits for JavaFX: a visual tutorial under Tutorials on the Outlook bar, showing that an orbit is falling around a planet"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-orbits-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
