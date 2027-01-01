plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Sets and Numbers for JavaFX: mathematics, lesson 1, under Learning System on the Outlook bar"

dependencies {
    implementation(project(":dframework-learning-fx"))
    implementation(project(":dframework-sets-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
