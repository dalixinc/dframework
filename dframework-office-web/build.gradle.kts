plugins {
    id("dframework.java-conventions")
    application
}

description = "Office for the web: a small server for this computer only, on the JDK's own HTTP server, that edits with the " +
    "same engine as the Swing and JavaFX versions and serves the browser version built in web/ " +
    "(web/office/index.html). Master Studio starts it from its App Decks group."

dependencies {
    implementation(project(":dframework-office-core"))
    implementation(project(":dframework-host"))
    testImplementation(testFixtures(project(":dframework-office-core")))   // a hundred pages
    // Runs an exported copy, and checks the login and hosted mode, as for every App Deck. Not DPaint itself.
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })
}

application {
    mainClass = "com.dframework.office.web.OfficeWeb"
    applicationName = "office-web"
}

// The browser version, built by `npm run build` in web/. Without a build there's nothing to copy, and the server says
// how to make one.
distributions.main {
    contents {
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("site")
            exclude("index.html", "tracker/**", "dscribbler/**", "dvisualiser/**", "dpaint/**", "applets/**")
        }
    }
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.office.web")
    }
}
