plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Special Relativity's engine: the Lorentz factor, length contraction and time dilation at a chosen speed, the speed read from what's typed, and the words both its Swing and JavaFX screens show"

dependencies {
    api(project(":dframework-core"))
}
