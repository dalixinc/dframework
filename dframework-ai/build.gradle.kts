plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Claude-backed AiAssistant for DFramework, using the Anthropic Java SDK"

dependencies {
    // Only the toolkit-neutral AiAssistant API: the assistant works in Swing and JavaFX hosts alike.
    api(project(":dframework-core"))
    implementation(libs.anthropic.java)
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.ai")
    }
}
