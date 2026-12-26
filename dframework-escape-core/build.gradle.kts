plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Escape Velocity's engine: the planets, escape velocity, the rocket's path after its engines stop, the speed read from what's typed, and the words its Swing and JavaFX screens show"

dependencies {
    // Special Relativity's engine: the pen both tutorials draw with, and the How it works file's format.
    api(project(":dframework-relativity-core"))
}
