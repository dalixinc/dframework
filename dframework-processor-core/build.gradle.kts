plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "How a Processor Works' engine: a small processor running a short program through fetch, decode and execute, the place in each choice, the pictures, and the words its Swing and JavaFX screens show"

dependencies {
    // Special Relativity's engine: the pen the pictures are drawn with, and the How it works format.
    api(project(":dframework-relativity-core"))
}
