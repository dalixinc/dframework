plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Knowledge Base for Swing: DFramework plugins listed under Knowledge Base on the Outlook bar, each opening an article from the Image 7 knowledge base"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-kb-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.kb.swing")
    }
}
