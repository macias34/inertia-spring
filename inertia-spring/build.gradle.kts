import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    `java-library`
    `maven-publish`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.power.assert)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

description = "inertia-spring: the Inertia.js v3 server protocol for Spring MVC"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// A library: every public declaration states its visibility and type on purpose.
kotlin {
    explicitApi()
}

dependencies {
    testImplementation(libs.kotest.runner.junit6)
    testImplementation(libs.kotest.assertions.core)
}

// Better assertion messages in tests: shows the value of every part of the expression.
@OptIn(ExperimentalKotlinGradlePluginApi::class)
powerAssert {
    functions = setOf("kotlin.assert", "io.kotest.matchers.shouldBe")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

spotless {
    kotlin {
        ktlint(libs.versions.ktlint.get())
    }
    kotlinGradle {
        ktlint(libs.versions.ktlint.get())
    }
}

// Published with publishToMavenLocal as io.github.macias34:<project name>.
publishing {
    publications {
        create<MavenPublication>("inertia") {
            from(components["java"])
        }
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// Rules that need type resolution (e.g. ForbiddenMethodCall) only run in detektMain/detektTest.
tasks.check {
    dependsOn("detektMain", "detektTest")
}
