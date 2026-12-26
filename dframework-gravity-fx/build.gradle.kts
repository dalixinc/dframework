plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "General Relativity for JavaFX: a visual tutorial under Tutorials on the Outlook bar, showing gravity as curved spacetime"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-gravity-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
