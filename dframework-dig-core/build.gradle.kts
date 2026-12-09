plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DNS Dig's engine: options, the command line, input rules and the output parser, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
