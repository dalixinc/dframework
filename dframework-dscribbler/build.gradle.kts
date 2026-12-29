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
    implementation(project(":dframework-kb"))   // shows the help
    runtimeOnly(project(":dframework-dscribbler-web"))   // its server, for Export DScribbler to put in a zip
    // Kunststoff (2004) is not published to Maven Central, so it is vendored in libs/. It joins the Theme menu.
    runtimeOnly(files("$rootDir/libs/kunststoff.jar"))
}

application {
    mainClass = "com.dframework.dscribbler.swing.DScribblerApp"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dscribbler.swing")
    }
}
