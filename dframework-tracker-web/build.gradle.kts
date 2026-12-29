plugins {
    id("dframework.java-conventions")
    application
}

description = "Tracker Three for the web: a small server, on the JDK's own HTTP server, that keeps each browser's " +
    "Tracker Three screens and serves the browser version built in web/ (web/tracker/index.html). The same pages, " +
    "Outlook bar, database connector, sample data and hashed passwords as the Swing and JavaFX versions. It runs on " +
    "its own, so it can be deployed to a server, and the demos start it from their App Decks group."

dependencies {
    implementation(project(":dframework-tracker-core"))
    implementation(project(":dframework-host"))
    // The checks of hosted mode that every App Deck's web version has.
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })
}

application {
    mainClass = "com.dframework.tracker.web.TrackerWeb"
    applicationName = "tracker-three-web"
}

// The browser version, built by `npm run build` in web/, goes in the download's site folder, so the download is
// everything a server needs. Without a build there's nothing to copy, and the server says how to make one.
distributions.main {
    contents {
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("site")
            // DFramework Web's own page and App Decks aren't Tracker Three's; its scripts and icons are shared.
            exclude("index.html", "dscribbler/**", "dvisualiser/**", "dpaint/**", "office/**", "applets/**")
        }
    }
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.tracker.web")
    }
}

// JasperReports' classes carry Jackson annotations that it needs only when running.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-classfile")
}
