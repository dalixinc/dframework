plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Escape Velocity for JavaFX: a visual tutorial under Tutorials on the Outlook bar, showing whether a rocket falls back or keeps going away after its engines stop"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-escape-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
