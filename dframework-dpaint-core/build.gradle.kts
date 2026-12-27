plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DPaint's engine: opens, saves, draws on, fills, crops and scales a picture, with undo and redo. It has no " +
    "Swing or JavaFX, so the Swing, JavaFX and web versions all use it."

dependencies {
    api(project(":dframework-core"))
}
