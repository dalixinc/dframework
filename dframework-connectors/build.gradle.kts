plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Connectors Demo for Swing: a DFramework plugin that queries a sample SQLite database (or MySQL or PostgreSQL) and calls a sample REST API"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-connectors-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.connectors.swing")
    }
}
