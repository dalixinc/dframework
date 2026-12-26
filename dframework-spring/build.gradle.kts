plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Spring and Spring Boot for Swing: a visual tutorial under Tutorials on the Outlook bar, stepping through Spring, Spring Boot, and Spring Cloud Data Flow's streams and tasks"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-spring-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.spring.swing")
    }
}
