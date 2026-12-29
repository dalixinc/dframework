plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DPaint for JavaFX: the same screen as the Swing one, on the same engine"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-dpaint-core"))
    testImplementation(testFixtures(project(":dframework-dpaint-core")))   // runs an exported copy
    implementation(project(":dframework-kb-fx"))   // shows the help
    runtimeOnly(project(":dframework-dpaint-web"))   // its server, for Export DPaint to put in a zip
}

// DPaint runs on the class path, as Tracker Three does. DPaintFx starts JavaFX from there.
application {
    mainClass = "com.dframework.dpaint.fx.DPaintFx"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dpaint.fx")
    }
}
