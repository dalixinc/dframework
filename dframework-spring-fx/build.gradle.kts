plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Spring and Spring Boot for JavaFX: a visual tutorial under Tutorials on the Outlook bar, stepping through Spring, Spring Boot, and Spring Cloud Data Flow's streams and tasks"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-spring-core"))
    // Special Relativity's JavaFX pieces: the drawing panel and the How it works window.
    implementation(project(":dframework-relativity-fx"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
