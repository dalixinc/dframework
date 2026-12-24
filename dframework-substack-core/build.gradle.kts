plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Substack RSS reader's engine: publication addresses to feed addresses, public RSS feeds read and filtered, and post text made readable, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
