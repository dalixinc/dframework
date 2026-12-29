plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DVisualiser for Swing: graphs, as a standalone App Deck. Several equations on one graph, with a box for " +
    "the value of each letter"

dependencies {
    implementation(project(":dframework-swing"))
    api(project(":dframework-dvisualiser-core"))
    implementation(project(":dframework-kb"))   // shows the help
    runtimeOnly(project(":dframework-dvisualiser-web"))   // its server, for Export DVisualiser to put in a zip
    // Kunststoff (2004) is not published to Maven Central, so it is vendored in libs/. It joins the Theme menu.
    runtimeOnly(files("$rootDir/libs/kunststoff.jar"))
}

application {
    mainClass = "com.dframework.dvisualiser.swing.DVisualiserApp"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dvisualiser.swing")
    }
}
