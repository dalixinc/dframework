plugins {
    id("dframework.java-conventions")
    id("dframework.deck-help")
    `java-library`
    `java-test-fixtures`   // runs an exported copy, for the tests of all three versions
}

description = "DPaint's engine: opens, saves, draws on, fills, crops and scales a picture, with undo and redo. It has no " +
    "Swing or JavaFX, so the Swing, JavaFX and web versions all use it."

dependencies {
    api(project(":dframework-core"))
    testFixturesImplementation(libs.assertj.core)
}

deckHelp {
    chapter = "DPaint"
}
