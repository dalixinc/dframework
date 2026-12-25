plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Special Relativity for JavaFX: a visual tutorial under Tutorials on the Outlook bar, showing length contraction and time dilation at a speed you choose"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-relativity-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
