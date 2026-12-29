plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "Tracker Three for Swing: the call tracker rebuilt from Tracker Two as a standalone App Deck of " +
    "Cartridges, with a splash, a login, an Outlook bar that shows what the user's access level allows, and " +
    "reports made with JasperReports"

dependencies {
    implementation(project(":dframework-swing"))
    api(project(":dframework-tracker-core"))
    implementation(project(":dframework-kb"))   // shows the help
    runtimeOnly(project(":dframework-tracker-web"))   // its server, for Export Tracker Three to put in a zip
    // Kunststoff (2004) is not published to Maven Central, so it is vendored in libs/. It joins the Theme menu.
    runtimeOnly(files("$rootDir/libs/kunststoff.jar"))
}

application {
    mainClass = "com.dframework.tracker.swing.TrackerThreeApp"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.tracker.swing")
    }
}

// JasperReports' classes carry Jackson annotations that it needs only when running.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-classfile")
}
