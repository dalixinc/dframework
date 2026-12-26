plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "How a Processor Works for JavaFX: a visual tutorial under Tutorials on the Outlook bar, stepping a small processor through fetch, decode and execute"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-processor-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
