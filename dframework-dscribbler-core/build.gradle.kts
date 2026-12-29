plugins {
    id("dframework.java-conventions")
    id("dframework.deck-help")
    `java-library`
}

description = "DScribbler's engine: notebooks of sections of pages, kept as plain text files on this computer, with " +
    "search, and the one desk that its Swing and JavaFX Cartridges draw."

dependencies {
    api(project(":dframework-core"))
}

deckHelp {
    chapter = "DScribbler"
}
