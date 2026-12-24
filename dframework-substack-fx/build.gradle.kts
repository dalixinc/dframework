plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Substack RSS reader for JavaFX: a DFramework plugin that reads the public RSS feeds of the Substack publications the reader adds, with no sign-in"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-substack-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}

// The tests read the engine's saved sample feeds in place of the web, so they never need the internet.
tasks.test {
    val samples = rootProject.file("dframework-substack-core/src/test/resources/com/dframework/substack")
    inputs.dir(samples)
    systemProperty("substack.samples", samples.absolutePath)
}
