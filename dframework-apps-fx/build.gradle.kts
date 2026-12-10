plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "App Manager for JavaFX: a DFramework plugin for quitting, restarting and resetting misbehaving apps"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-apps-core"))
}
