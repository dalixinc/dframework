plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Port Watch's engine: which programs are listening on which ports, and who they're talking to, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
