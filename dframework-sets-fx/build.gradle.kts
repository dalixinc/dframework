plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Sets and Numbers for JavaFX: the first mathematics lesson, under Learning System on the Outlook bar"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-sets-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
