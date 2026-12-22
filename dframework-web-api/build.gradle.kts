plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DFramework Web's local API: what the browser version can ask the desktop demos for: Local dig, Certificate Inspector's host check and Signature Manager's keyring"

dependencies {
    // DNS Dig's engine: its input rules, options, command, output reader and wording, so nothing is copied.
    api(project(":dframework-dig-core"))
    // Certificate Inspector's and Signature Manager's engines, for their Local mode.
    implementation(project(":dframework-certs-core"))
    implementation(project(":dframework-sig-core"))
}
