plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Adding to Towers' engine: adding, multiplying, and multiplying beyond counting, the exercises, the drawings, and the words its Swing and JavaFX screens show"

dependencies {
    api(project(":dframework-learning-core"))
}
