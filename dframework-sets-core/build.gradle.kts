plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Sets and Numbers' engine: sets of things, Venn diagrams with a name for every way to colour them, the exercises, the drawings, and the words its Swing and JavaFX screens show"

dependencies {
    api(project(":dframework-learning-core"))
    // Special Relativity's pen, and the format of How it works.
    api(project(":dframework-relativity-core"))
}
