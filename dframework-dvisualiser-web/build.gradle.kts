plugins {
    id("dframework.java-conventions")
    application
}

description = "DVisualiser for the web: a small server for this computer only, on the JDK's own HTTP server, that works " +
    "the graphs out with the same engine as the Swing and JavaFX versions and serves the browser version built in " +
    "web/ (web/dvisualiser/index.html). Master Studio starts it from its App Decks group."

dependencies {
    implementation(project(":dframework-dvisualiser-core"))
    implementation(project(":dframework-host"))
    // The checks of the login that every App Deck's web version has.
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })
}

application {
    mainClass = "com.dframework.dvisualiser.web.DVisualiserWeb"
    applicationName = "dvisualiser-web"
}

// The browser version, built by `npm run build` in web/. Without a build there's nothing to copy, and the server says
// how to make one.
distributions.main {
    contents {
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("site")
            exclude("index.html", "tracker/**", "dscribbler/**", "dpaint/**", "office/**", "applets/**")
        }
    }
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dvisualiser.web")
    }
}
