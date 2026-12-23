plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "inertia-spring"

// One place for repositories: the root project needs them too, for the ktlint that Spotless runs.
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

include(
    "inertia-spring",
    "inertia-spring-vite",
    "inertia-spring-boot-starter",
    "conformance",
    "examples:gallery",
)
