plugins {
    id("dframework.java-conventions")
    id("dframework.deck-help")
    `java-library`
}

description = "DVisualiser's engine: reads equations, works out their values and the points to plot, chooses the " +
    "ranges, and draws the graph with a pen each toolkit provides. It has no Swing or JavaFX, so a web version can use it."

dependencies {
    api(project(":dframework-core"))
}

deckHelp {
    chapter = "DVisualiser"
}
