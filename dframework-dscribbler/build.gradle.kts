plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DScribbler for Swing: a note program, as a standalone App Deck. Notebooks, sections and pages of plain " +
    "text on one screen, saved as you type, with search"

dependencies {
    implementation(project(":dframework-swing"))
    api(project(":dframework-dscribbler-core"))
}

application {
    mainClass = "com.dframework.dscribbler.swing.DScribblerApp"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dscribbler.swing")
    }
}
