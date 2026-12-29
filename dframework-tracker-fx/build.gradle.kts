plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "Tracker Three for JavaFX: the same call tracker as the Swing one, with the same screens, access " +
    "levels, database and reports, drawn in JavaFX"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-tracker-core"))
    implementation(project(":dframework-kb-fx"))   // shows the help
    runtimeOnly(project(":dframework-tracker-web"))   // its server, for Export Tracker Three to put in a zip
}

// Tracker Three runs on the class path, as the Swing one does: JasperReports and the libraries it brings aren't
// modules. TrackerThreeFx starts JavaFX from there.
application {
    mainClass = "com.dframework.tracker.fx.TrackerThreeFx"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.tracker.fx")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-classfile")
}
