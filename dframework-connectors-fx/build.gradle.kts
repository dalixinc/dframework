plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Connectors Demo for JavaFX: a DFramework plugin that queries a sample SQLite database (or MySQL or PostgreSQL) and calls a sample REST API"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-connectors-core"))
}

// AtlantaFX and two of the JDBC drivers are automatic modules.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
