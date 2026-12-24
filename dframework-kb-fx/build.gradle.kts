plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Knowledge Base for JavaFX: DFramework plugins listed under Knowledge Base on the Outlook bar, each opening an article from the Image 7 knowledge base"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-kb-core"))
}

// AtlantaFX is an automatic module.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}
