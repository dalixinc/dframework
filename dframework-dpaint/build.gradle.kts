plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DPaint for Swing: open, draw on, crop, scale and save pictures, as a standalone App Deck"

dependencies {
    implementation(project(":dframework-swing"))
    api(project(":dframework-dpaint-core"))
    testImplementation(testFixtures(project(":dframework-dpaint-core")))   // runs an exported copy
    implementation(project(":dframework-kb"))   // shows the help
    runtimeOnly(project(":dframework-dpaint-web"))   // its server, for Export DPaint to put in a zip
    // Kunststoff (2004) is not published to Maven Central, so it is vendored in libs/. It joins the Theme menu.
    runtimeOnly(files("$rootDir/libs/kunststoff.jar"))
}

application {
    mainClass = "com.dframework.dpaint.swing.DPaintApp"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dpaint.swing")
    }
}
