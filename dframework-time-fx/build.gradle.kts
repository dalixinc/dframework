plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Time in Java for JavaFX: a DFramework plugin that walks through Java's date and time APIs, running every example live"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-time-core"))
}
