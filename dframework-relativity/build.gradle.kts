plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Special Relativity for Swing: a visual tutorial under Tutorials on the Outlook bar, showing length contraction and time dilation at a speed you choose"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-relativity-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.relativity.swing")
    }
}
