plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Git Browser for JavaFX: a DFramework plugin for exploring git repositories read-only, showing every command it runs"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-git-core"))
}
