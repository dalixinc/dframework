plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "DPaint for JavaFX: the same screen as the Swing one, on the same engine"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-dpaint-core"))
    implementation(project(":dframework-kb-fx"))   // shows the help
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
