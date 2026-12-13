plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "OS Commander for JavaFX: a DFramework plugin showing what is in this computer and its operating system"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-os-core"))
}
