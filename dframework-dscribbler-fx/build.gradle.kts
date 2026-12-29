plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DScribbler for JavaFX: the same note program as the Swing one, with the same screen and the same notes, " +
    "drawn in JavaFX"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-dscribbler-core"))
    implementation(project(":dframework-kb-fx"))   // shows the help
    runtimeOnly(project(":dframework-dscribbler-web"))   // its server, for Export DScribbler to put in a zip
    implementation(libs.richtextfx)   // JavaFX 21's own text box can't show pictures
}

// DScribbler runs on the class path, as Tracker Three does. DScribblerFx starts JavaFX from there.
application {
    mainClass = "com.dframework.dscribbler.fx.DScribblerFx"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dscribbler.fx")
    }
}
