plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Orbits' engine: the rocket's path after its engines stop sideways above a planet, circular orbital speed and escape velocity at that height, the height and speed read from what's typed, and the words its Swing and JavaFX screens show"

dependencies {
    // Escape Velocity's engine: the planets, the speed read from what's typed, and its words for numbers; and
    // through it Special Relativity's pen and How it works format.
    api(project(":dframework-escape-core"))
}
