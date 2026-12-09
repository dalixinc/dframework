plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Git Browser's engine: its commands, input rules and parsers, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
