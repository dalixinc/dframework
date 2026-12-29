plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DVisualiser for JavaFX: the same graphs and the same screen as the Swing one, drawn in JavaFX"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-dvisualiser-core"))
    implementation(project(":dframework-kb-fx"))   // shows the help
}

// DVisualiser runs on the class path, as Tracker Three does. DVisualiserFx starts JavaFX from there.
application {
    mainClass = "com.dframework.dvisualiser.fx.DVisualiserFx"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dvisualiser.fx")
    }
}
