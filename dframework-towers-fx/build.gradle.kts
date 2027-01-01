plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Adding to Towers for JavaFX: mathematics, lesson 2, under Learning System on the Outlook bar"

dependencies {
    implementation(project(":dframework-learning-fx"))
    implementation(project(":dframework-towers-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
