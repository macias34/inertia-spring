import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    `java-library`
    `maven-publish`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.power.assert)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

description = "inertia-spring Spring Boot starter: the Inertia beans, configured from inertia.* in application.yaml"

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
    api(platform(libs.spring.boot.dependencies))
    api(project(":inertia-spring"))
    api(project(":inertia-spring-vite"))
    api(libs.spring.boot.starter.webmvc)
    api(libs.spring.boot.starter.validation)
    // Boot binds inertia.* to constructors with defaults through Kotlin reflection, and its JsonMapper needs the Kotlin module.
    api(libs.jackson.module.kotlin)
    api(libs.spring.boot.autoconfigure)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.webmvc.test)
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

// Published as io.github.macias34:<project name> with publishToMavenLocal; apps in this repository use the project directly.
publishing {
    publications {
        create<MavenPublication>("inertiaBootStarter") {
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
