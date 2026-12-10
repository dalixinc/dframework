plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "App Manager's engine: the apps and services you're running, and the commands that quit, restart or reset them, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
