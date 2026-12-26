plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Spring and Spring Boot's engine: the tour's four parts (Spring, Spring Boot, and Spring Cloud Data Flow's streams and tasks), the place in each, the pictures, and the words its Swing and JavaFX screens show"

dependencies {
    // Special Relativity's engine: the pen the tutorials draw with, and the How it works file's format.
    api(project(":dframework-relativity-core"))
}
