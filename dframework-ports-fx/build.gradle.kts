plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Port Watch for JavaFX: a DFramework plugin showing who is listening on which port and who they're talking to"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-ports-core"))
}
