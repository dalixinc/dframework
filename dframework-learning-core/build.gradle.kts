plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "What the Image 7 Learning System's lessons share: where each comes in its series, the file its words and exercises are in, practising with them, a part of a lesson to build on, and the shapes lessons draw"

dependencies {
    // Special Relativity's pen, and the format of How it works.
    api(project(":dframework-relativity-core"))
}
