plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "OS Commander's engine: which operating system this is and what's in the computer, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
