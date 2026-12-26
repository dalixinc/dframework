plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "General Relativity's engine: the lift, curved spacetime, light bending and clocks in gravity, the place in each of its four parts, and the words its Swing and JavaFX screens show"

dependencies {
    // Orbits' engine: the height read from what's typed; and through it Escape Velocity's planets and words for
    // numbers, and Special Relativity's pen and How it works format.
    api(project(":dframework-orbits-core"))
}
