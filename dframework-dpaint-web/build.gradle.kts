plugins {
    id("dframework.java-conventions")
    application
}

description = "DPaint for the web: a small server for this computer only, on the JDK's own HTTP server, that paints with the " +
    "same engine as the Swing and JavaFX versions and serves the browser version built in web/ " +
    "(web/dpaint/index.html). Master Studio starts it from its App Decks group."

dependencies {
    implementation(project(":dframework-dpaint-core"))
    implementation(project(":dframework-host"))
    testImplementation(testFixtures(project(":dframework-dpaint-core")))   // runs an exported copy
}

application {
    mainClass = "com.dframework.dpaint.web.DPaintWeb"
    applicationName = "dpaint-web"
}

// The browser version, built by `npm run build` in web/. Without a build there's nothing to copy, and the server says
// how to make one.
distributions.main {
    contents {
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("site")
            exclude("index.html", "tracker/**", "dscribbler/**", "dvisualiser/**", "office/**", "applets/**")
        }
    }
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dpaint.web")
    }
}
