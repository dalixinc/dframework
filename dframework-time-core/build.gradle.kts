plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Time in Java's engine: the lessons, the in-memory snippet runner and what it reports, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
    // The Joda-Time lessons run real Joda-Time code, so it must be loaded wherever they run.
    implementation(libs.joda.time)
}

// Joda-Time is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
