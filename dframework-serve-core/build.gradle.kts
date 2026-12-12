plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The D Server's engine: serve a folder over HTTP with the JDK's own file server, and report each request, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
