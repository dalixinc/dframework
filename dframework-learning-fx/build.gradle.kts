plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The Image 7 Learning System's screen for JavaFX: one for every lesson, and the Cartridge that each lesson extends"

dependencies {
    api(project(":dframework-fx"))
    api(project(":dframework-learning-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
    // The screen is tested with every lesson.
    testImplementation(project(":dframework-sets-core"))
    testImplementation(project(":dframework-towers-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic,-requires-transitive-automatic")
}
